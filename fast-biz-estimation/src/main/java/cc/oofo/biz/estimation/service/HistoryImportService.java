package cc.oofo.biz.estimation.service;

import java.io.BufferedInputStream;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.context.AnalysisContext;
import com.alibaba.excel.event.AnalysisEventListener;
import com.alibaba.excel.metadata.data.ReadCellData;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;

import cc.oofo.biz.estimation.dto.HistoryImportReport;
import cc.oofo.biz.estimation.entity.HistoryPart;
import cc.oofo.biz.estimation.entity.HistoryStep;
import cc.oofo.biz.estimation.mapper.HistoryPartMapper;
import cc.oofo.biz.estimation.mapper.HistoryStepMapper;
import cc.oofo.framework.exception.BizException;
import cc.oofo.system.file.entity.SysFile;
import cc.oofo.system.file.service.SysFileService;
import cc.oofo.utils.IdUtil;
import cc.oofo.utils.context.AuditContextHolder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
@RequiredArgsConstructor
public class HistoryImportService {
    public static final String IMPORT_BIZ_TYPE = "machining_history_import";
    private static final String XLSX_CONTENT_TYPE =
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    private static final long MAX_FILE_SIZE = 20L * 1024 * 1024;
    private static final int MAX_ROWS = 100_000;
    private static final int MAX_WARNINGS = 100;
    private static final int BATCH_SIZE = 500;

    private final SysFileService fileService;
    private final HistoryPartMapper historyPartMapper;
    private final HistoryStepMapper historyStepMapper;
    private final EstimationFileCleanupService fileCleanupService;

    @Transactional
    public HistoryImportReport importFile(String fileId) {
        SysFile file = fileService.getById(fileId);
        if (file == null) throw new BizException("导入文件不存在");
        if (!IMPORT_BIZ_TYPE.equals(file.getBizType())) throw new BizException("文件业务类型不是历史工时导入");
        if (!"xlsx".equalsIgnoreCase(file.getExt())) throw new BizException("只支持 .xlsx 文件");
        if (file.getSize() == null || file.getSize() <= 0 || file.getSize() > MAX_FILE_SIZE) {
            throw new BizException("Excel 文件不能超过20MB");
        }
        if (!XLSX_CONTENT_TYPE.equalsIgnoreCase(file.getContentType())) {
            throw new BizException("文件MIME类型不是XLSX");
        }

        ParsedWorkbook parsed = new ParsedWorkbook();
        try (BufferedInputStream input = new BufferedInputStream(fileService.download(fileId))) {
            input.mark(8);
            byte[] header = input.readNBytes(4);
            input.reset();
            if (!isZipHeader(header)) throw new BizException("文件头不是有效XLSX");
            EasyExcel.read(input, new HistoryRowListener(parsed)).headRowNumber(1).doReadAll();
        } catch (BizException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new BizException("Excel 文件解析失败：" + exception.getMessage());
        }
        if (parsed.parts.isEmpty()) throw new BizException("未识别到零件号、料号或编码列");
        scheduleSourceFileCleanup(persist(parsed, fileId));
        return parsed.report;
    }

    private static boolean isZipHeader(byte[] header) {
        return header.length == 4 && header[0] == 0x50 && header[1] == 0x4b
                && ((header[2] == 0x03 && header[3] == 0x04)
                        || (header[2] == 0x05 && header[3] == 0x06)
                        || (header[2] == 0x07 && header[3] == 0x08));
    }

    public void deleteImportFile(String fileId) {
        SysFile file = fileService.getById(fileId);
        if (file == null) return;
        if (!IMPORT_BIZ_TYPE.equals(file.getBizType())) throw new BizException("文件业务类型不是历史工时导入");
        if (historyPartMapper.selectCount(Wrappers.<HistoryPart>lambdaQuery()
                .eq(HistoryPart::getSourceFileId, fileId)) > 0) {
            throw new BizException("历史导入文件已被导入结果引用，不能删除");
        }
        fileCleanupService.deleteAfterCommit(fileId);
    }

    private Set<String> persist(ParsedWorkbook parsed, String sourceFileId) {
        Map<String, HistoryPart> existing = new HashMap<>();
        historyPartMapper.selectList(null).forEach(part -> existing.putIfAbsent(
                key(part.getPartNo(), part.getDrawingRevision()), part));
        AuditStamp audit = auditStamp();
        List<HistoryPart> importedParts = new ArrayList<>(parsed.parts.size());
        Set<String> replacedSourceFileIds = new LinkedHashSet<>();

        for (ImportedPart imported : parsed.parts.values()) {
            String importedKey = key(imported.partNo, imported.drawingRevision);
            HistoryPart part = existing.get(importedKey);
            if (part == null) {
                part = new HistoryPart();
                part.setId(IdUtil.generateId());
                part.setPartNo(imported.partNo);
                part.setDrawingRevision(imported.drawingRevision);
                part.setEnabled(true);
                fillCreated(part, audit);
                existing.put(importedKey, part);
            }
            merge(part, imported);
            if (text(part.getSourceFileId()) && !part.getSourceFileId().equals(sourceFileId)) {
                replacedSourceFileIds.add(part.getSourceFileId());
            }
            part.setSourceFileId(sourceFileId);
            fillUpdated(part, audit);
            importedParts.add(part);
        }
        inBatches(importedParts, historyPartMapper::batchUpsert);

        List<String> stepPartIds = new ArrayList<>(parsed.steps.size());
        List<HistoryStep> replacementSteps = new ArrayList<>();
        for (Map.Entry<String, List<ImportedStep>> entry : parsed.steps.entrySet()) {
            HistoryPart part = existing.get(entry.getKey());
            if (part == null) continue;
            stepPartIds.add(part.getId());
            int seq = 1;
            for (ImportedStep imported : entry.getValue()) {
                HistoryStep step = new HistoryStep();
                step.setId(IdUtil.generateId());
                step.setHistoryPartId(part.getId());
                step.setSeqNo(seq++);
                step.setProcessName(imported.processName);
                step.setMachineClass(imported.machineClass);
                step.setRunMinutes(nvl(imported.runMinutes));
                step.setSetupMinutes(nvl(imported.setupMinutes));
                step.setHistoricalUnitPrice(imported.historicalUnitPrice);
                fillCreated(step, audit);
                replacementSteps.add(step);
            }
        }
        inBatches(stepPartIds, historyStepMapper::deletePreviousVersionsByHistoryPartIds);
        inBatches(stepPartIds, ids -> historyStepMapper.softDeleteActiveByHistoryPartIds(
                ids, audit.userName(), audit.userId(), audit.timestamp()));
        inBatches(replacementSteps, historyStepMapper::batchInsert);
        parsed.report.setPartCount(parsed.parts.size());
        parsed.report.setStepCount(parsed.steps.values().stream().mapToInt(List::size).sum());
        return replacedSourceFileIds;
    }

    private void scheduleSourceFileCleanup(Set<String> sourceFileIds) {
        if (sourceFileIds.isEmpty()) return;
        Runnable cleanup = () -> sourceFileIds.forEach(this::deleteSourceFileIfUnreferenced);
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            cleanup.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                cleanup.run();
            }
        });
    }

    private void deleteSourceFileIfUnreferenced(String fileId) {
        try {
            if (historyPartMapper.selectCount(Wrappers.<HistoryPart>lambdaQuery()
                    .eq(HistoryPart::getSourceFileId, fileId)) == 0 && fileService.getById(fileId) != null) {
                fileCleanupService.deleteInNewTransaction(fileId);
            }
        } catch (RuntimeException exception) {
            log.warn("清理已失去引用的历史导入文件失败，fileId={}", fileId, exception);
        }
    }

    private static void fillCreated(HistoryPart part, AuditStamp audit) {
        part.setCreatedBy(audit.userName());
        part.setCreatedId(audit.userId());
        part.setCreatedAt(audit.timestamp());
        part.setIsDeleted(false);
        fillUpdated(part, audit);
    }

    private static void fillCreated(HistoryStep step, AuditStamp audit) {
        step.setCreatedBy(audit.userName());
        step.setCreatedId(audit.userId());
        step.setCreatedAt(audit.timestamp());
        step.setIsDeleted(false);
        step.setUpdatedBy(audit.userName());
        step.setUpdatedId(audit.userId());
        step.setUpdatedAt(audit.timestamp());
    }

    private static void fillUpdated(HistoryPart part, AuditStamp audit) {
        part.setUpdatedBy(audit.userName());
        part.setUpdatedId(audit.userId());
        part.setUpdatedAt(audit.timestamp());
    }

    private static AuditStamp auditStamp() {
        return new AuditStamp(
                AuditContextHolder.getUserNameOrDefault("系统管理员"),
                AuditContextHolder.getUserIdOrDefault("NOT_LOGIN"),
                new Timestamp(System.currentTimeMillis()));
    }

    private static <T> void inBatches(List<T> values, Consumer<List<T>> operation) {
        for (int start = 0; start < values.size(); start += BATCH_SIZE) {
            operation.accept(values.subList(start, Math.min(values.size(), start + BATCH_SIZE)));
        }
    }

    private static BigDecimal nvl(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private static void merge(HistoryPart target, ImportedPart source) {
        if (text(source.partName)) target.setPartName(source.partName);
        if (text(source.drawingRevision)) target.setDrawingRevision(source.drawingRevision);
        if (text(source.category)) target.setCategory(source.category);
        if (text(source.materialCode)) target.setMaterialCode(source.materialCode);
        if (text(source.dimensions)) target.setDimensions(source.dimensions);
        if (text(source.sourceNo)) target.setSourceNo(source.sourceNo);
        if (source.historicalPrice != null) target.setHistoricalPrice(source.historicalPrice);
        target.setEnabled(true);
    }

    private static final class HistoryRowListener extends AnalysisEventListener<Map<Integer, String>> {
        private final ParsedWorkbook parsed;
        private Map<Integer, String> headers = Map.of();

        private HistoryRowListener(ParsedWorkbook parsed) {
            this.parsed = parsed;
        }

        @Override
        public void invokeHeadMap(Map<Integer, String> headMap, AnalysisContext context) {
            headers = new HashMap<>();
            headMap.forEach((index, name) -> headers.put(index, normalizeHeader(name)));
        }

        @Override
        public void invokeHead(Map<Integer, ReadCellData<?>> headMap, AnalysisContext context) {
            Map<Integer, String> values = new HashMap<>();
            headMap.forEach((index, cell) -> values.put(index, cell.getStringValue()));
            invokeHeadMap(values, context);
        }

        @Override
        public void invoke(Map<Integer, String> row, AnalysisContext context) {
            parsed.report.setTotalRows(parsed.report.getTotalRows() + 1);
            if (parsed.report.getTotalRows() > MAX_ROWS) throw new BizException("Excel 数据不能超过10万行");

            String partNo = value(row, headers, "零件号", "料号", "编码");
            if (!text(partNo)) {
                parsed.report.setSkippedRows(parsed.report.getSkippedRows() + 1);
                return;
            }
            String drawingRevision = value(row, headers, "图纸版本", "版次", "版本号", "REV");
            String partKey = key(partNo, drawingRevision);
            ImportedPart part = parsed.parts.computeIfAbsent(partKey, ignored -> new ImportedPart(partNo));
            part.drawingRevision = prefer(drawingRevision, part.drawingRevision);
            part.partName = prefer(value(row, headers, "零件名称", "料品"), part.partName);
            part.category = prefer(value(row, headers, "三级料品"), part.category);
            part.materialCode = prefer(value(row, headers, "原材料", "材料"), part.materialCode);
            part.dimensions = prefer(value(row, headers, "零件轮廓尺寸(长*宽*高)", "轮廓尺寸", "尺寸"), part.dimensions);
            part.sourceNo = prefer(value(row, headers, "价格来源", "审价编号", "工时编号"), part.sourceNo);
            BigDecimal historicalPrice = decimal(row, context, "价格基线", "未税合计", "价格(未税)", "未税报价合计");
            requireNonNegative(historicalPrice, "历史未税价格", context);
            part.historicalPrice = prefer(historicalPrice, part.historicalPrice);

            String processName = value(row, headers, "工序名称");
            if (!text(processName)) processName = firstValue(row, headers, "工序");
            String machineClass = value(row, headers, "加工分类");
            BigDecimal runMinutes = decimal(row, context, "运行工时(min)", "厂家运行工时(min)");
            BigDecimal setupMinutes = decimal(row, context, "准结工时(min)", "厂家准结工时(min)");
            BigDecimal unitPrice = decimal(row, context, "未税单价");
            requireNonNegative(runMinutes, "运行工时", context);
            requireNonNegative(setupMinutes, "准结工时", context);
            requireNonNegative(unitPrice, "工序未税单价", context);
            if (text(processName) && (runMinutes != null || setupMinutes != null || text(machineClass))) {
                requireSingleProcessSheet(partKey, partNo, drawingRevision, context);
                parsed.steps.computeIfAbsent(partKey, ignored -> new ArrayList<>())
                        .add(new ImportedStep(processName, machineClass, runMinutes, setupMinutes, unitPrice));
            }
        }

        private void requireSingleProcessSheet(String partKey, String partNo, String drawingRevision,
                AnalysisContext context) {
            int sheetNo = context.readSheetHolder().getSheetNo();
            String sheetName = context.readSheetHolder().getSheetName();
            ProcessSheet first = parsed.processSheets.putIfAbsent(partKey, new ProcessSheet(sheetNo, sheetName));
            if (first == null || first.sheetNo() == sheetNo) return;
            String revision = text(drawingRevision) ? drawingRevision.trim() : "未提供";
            throw new BizException("零件 " + partNo.trim() + "（版次 " + revision
                    + "）在多个工序型 Sheet 中出现：" + first.sheetName() + "、" + sheetName);
        }

        private BigDecimal decimal(Map<Integer, String> row, AnalysisContext context, String... aliases) {
            String value = value(row, headers, aliases);
            if (!text(value)) return null;
            try {
                return new BigDecimal(value.replace(",", "").trim());
            } catch (NumberFormatException exception) {
                if (parsed.report.getWarnings().size() < MAX_WARNINGS) {
                    String sheet = context.readSheetHolder().getSheetName();
                    int rowNumber = context.readRowHolder().getRowIndex() + 1;
                    parsed.report.getWarnings().add(sheet + " 第" + rowNumber + "行数字格式无法识别：" + value);
                }
                return null;
            }
        }

        private static void requireNonNegative(BigDecimal value, String name, AnalysisContext context) {
            if (value == null || value.signum() >= 0) return;
            String sheet = context.readSheetHolder().getSheetName();
            int rowNumber = context.readRowHolder().getRowIndex() + 1;
            throw new BizException(sheet + " 第" + rowNumber + "行" + name + "不能小于0");
        }

        @Override
        public void doAfterAllAnalysed(AnalysisContext context) {
        }
    }

    private static String value(Map<Integer, String> row, Map<Integer, String> headers, String... aliases) {
        for (String alias : aliases) {
            String normalized = normalizeHeader(alias);
            for (Map.Entry<Integer, String> header : headers.entrySet()) {
                if (normalized.equals(header.getValue())) {
                    String value = row.get(header.getKey());
                    if (text(value)) return value.trim();
                }
            }
        }
        return null;
    }

    private static String firstValue(Map<Integer, String> row, Map<Integer, String> headers, String headerName) {
        String normalized = normalizeHeader(headerName);
        return headers.entrySet().stream().filter(entry -> normalized.equals(entry.getValue()))
                .sorted(Map.Entry.comparingByKey()).map(entry -> row.get(entry.getKey()))
                .filter(HistoryImportService::text).map(String::trim).findFirst().orElse(null);
    }

    private static String normalizeHeader(String value) {
        return value == null ? "" : value.replaceAll("\\s+", "").replace('（', '(').replace('）', ')').trim();
    }

    private static String prefer(String value, String fallback) { return text(value) ? value : fallback; }
    private static BigDecimal prefer(BigDecimal value, BigDecimal fallback) { return value != null ? value : fallback; }
    private static String key(String value) { return value == null ? "" : value.trim().toUpperCase(); }
    private static String key(String partNo, String drawingRevision) {
        return key(partNo) + '\u0000' + key(drawingRevision);
    }
    private static boolean text(String value) { return value != null && !value.isBlank(); }

    private static final class ParsedWorkbook {
        private final HistoryImportReport report = new HistoryImportReport();
        private final Map<String, ImportedPart> parts = new LinkedHashMap<>();
        private final Map<String, List<ImportedStep>> steps = new LinkedHashMap<>();
        private final Map<String, ProcessSheet> processSheets = new HashMap<>();
    }

    private static final class ImportedPart {
        private final String partNo;
        private String drawingRevision;
        private String partName;
        private String category;
        private String materialCode;
        private String dimensions;
        private String sourceNo;
        private BigDecimal historicalPrice;

        private ImportedPart(String partNo) { this.partNo = partNo.trim(); }
    }

    private record ImportedStep(String processName, String machineClass, BigDecimal runMinutes,
            BigDecimal setupMinutes, BigDecimal historicalUnitPrice) {
    }

    private record ProcessSheet(int sheetNo, String sheetName) {
    }

    private record AuditStamp(String userName, String userId, Timestamp timestamp) {
    }
}
