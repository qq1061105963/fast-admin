package cc.oofo.biz.estimation.service;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;

import org.springframework.beans.BeanUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import cc.oofo.biz.estimation.dto.AttachDrawingDto;
import cc.oofo.biz.estimation.dto.FeatureUpdateDto;
import cc.oofo.biz.estimation.dto.QuoteCreateDto;
import cc.oofo.biz.estimation.dto.QuoteDetailDto;
import cc.oofo.biz.estimation.dto.QuoteQuery;
import cc.oofo.biz.estimation.dto.QuoteStepDto;
import cc.oofo.biz.estimation.dto.QuoteStepsSaveDto;
import cc.oofo.biz.estimation.dto.QuoteUpdateDto;
import cc.oofo.biz.estimation.dto.ReviewDto;
import cc.oofo.biz.estimation.dto.SchemeCostsDto;
import cc.oofo.biz.estimation.entity.AnalysisSnapshot;
import cc.oofo.biz.estimation.entity.DrawingPreview;
import cc.oofo.biz.estimation.entity.HistoryPart;
import cc.oofo.biz.estimation.entity.HistoryStep;
import cc.oofo.biz.estimation.entity.QuoteScheme;
import cc.oofo.biz.estimation.entity.QuoteStep;
import cc.oofo.biz.estimation.entity.QuoteTask;
import cc.oofo.biz.estimation.entity.ReviewLog;
import cc.oofo.biz.estimation.entity.SimilarCandidate;
import cc.oofo.biz.estimation.enums.QuoteAnalysisStatus;
import cc.oofo.biz.estimation.enums.QuoteReviewStatus;
import cc.oofo.biz.estimation.mapper.AnalysisSnapshotMapper;
import cc.oofo.biz.estimation.mapper.HistoryPartMapper;
import cc.oofo.biz.estimation.mapper.HistoryStepMapper;
import cc.oofo.biz.estimation.mapper.QuoteSchemeMapper;
import cc.oofo.biz.estimation.mapper.QuoteStepMapper;
import cc.oofo.biz.estimation.mapper.QuoteTaskMapper;
import cc.oofo.biz.estimation.mapper.ReviewLogMapper;
import cc.oofo.biz.estimation.mapper.SimilarCandidateMapper;
import cc.oofo.framework.core.service.BaseService;
import cc.oofo.framework.exception.BizException;
import cc.oofo.system.file.entity.SysFile;
import cc.oofo.system.file.service.SysFileService;
import lombok.RequiredArgsConstructor;

@Service
@Transactional
@RequiredArgsConstructor
public class QuoteService extends BaseService<QuoteTask> {
    public static final String DRAWING_BIZ_TYPE = "machining_quote_drawing";
    public static final String EXPORT_BIZ_TYPE = "machining_quote_export";
    private static final String PROCESSING_ONLY = "PROCESSING_ONLY";
    private static final String PROCESSING_WITH_MATERIAL = "PROCESSING_WITH_MATERIAL";
    private static final long MAX_PDF_SIZE = 50L * 1024 * 1024;
    private static final DateTimeFormatter TASK_NO_FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");

    private final SysFileService fileService;
    private final QuoteTaskMapper taskMapper;
    private final QuoteSchemeMapper schemeMapper;
    private final QuoteStepMapper stepMapper;
    private final AnalysisSnapshotMapper snapshotMapper;
    private final SimilarCandidateMapper candidateMapper;
    private final ReviewLogMapper reviewLogMapper;
    private final HistoryPartMapper historyPartMapper;
    private final HistoryStepMapper historyStepMapper;
    private final PricingService pricingService;
    private final QuoteAnalysisService analysisService;
    private final EstimationFileReferenceChecker fileReferenceChecker;
    private final EstimationFileCleanupService fileCleanupService;
    private final DrawingPreviewService previewService;
    private final TimeFeedbackService timeFeedbackService;
    private final ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public Page<QuoteTask> page(QuoteQuery query) {
        if (query.getCustomerOrProject() != null && !query.getCustomerOrProject().isBlank()) {
            String keyword = query.getCustomerOrProject().trim();
            query.getQueryWrapper().and(wrapper -> wrapper.like("customer_name", keyword)
                    .or().like("project_name", keyword));
        }
        if (query.getQuoteType() != null && !query.getQuoteType().isBlank()) {
            query.getQueryWrapper().eq("quote_type", query.getQuoteType());
        }
        query.getQueryWrapper().orderByDesc("created_at");
        return page(query.getMPPage(), query.getQueryWrapper());
    }

    @Transactional(readOnly = true)
    public QuoteDetailDto detail(String id) {
        QuoteTask task = required(id);
        QuoteDetailDto.DrawingFileInfo drawingFile = drawingFileInfo(task.getDrawingFileId());
        List<QuoteDetailDto.DrawingPreviewInfo> drawingPreviews = previewService
                .list(id, task.getDrawingFileId()).stream()
                .map(preview -> QuoteDetailDto.DrawingPreviewInfo.builder()
                        .pageNo(preview.getPageNo())
                        .pageCount(preview.getPageCount())
                        .width(preview.getWidth())
                        .height(preview.getHeight())
                        .size(preview.getSize())
                        .analysisGeneration(preview.getAnalysisGeneration())
                        .build())
                .toList();
        AnalysisSnapshot latest = snapshotMapper.selectOne(Wrappers.<AnalysisSnapshot>lambdaQuery()
                .eq(AnalysisSnapshot::getTaskId, id).orderByDesc(AnalysisSnapshot::getCreatedAt).last("LIMIT 1"));
        List<QuoteDetailDto.CandidateDetail> candidates = candidateMapper
                .selectList(Wrappers.<SimilarCandidate>lambdaQuery()
                        .eq(SimilarCandidate::getTaskId, id).orderByAsc(SimilarCandidate::getRankNo))
                .stream().map(candidate -> {
                    HistoryPart historyPart = historyPartMapper.selectById(candidate.getHistoryPartId());
                    List<HistoryStep> historySteps = historyStepMapper.selectList(Wrappers.<HistoryStep>lambdaQuery()
                            .eq(HistoryStep::getHistoryPartId, candidate.getHistoryPartId())
                            .orderByAsc(HistoryStep::getSeqNo));
                    return QuoteDetailDto.CandidateDetail.builder().candidate(candidate)
                            .historyPart(candidateHistoryPart(historyPart)).historySteps(historySteps).build();
                }).toList();
        List<QuoteDetailDto.SchemeDetail> schemes = schemeDetails(id);
        List<QuoteDetailDto.ReviewLogInfo> logs = reviewLogMapper.selectList(Wrappers.<ReviewLog>lambdaQuery()
                .eq(ReviewLog::getTaskId, id).orderByAsc(ReviewLog::getCreatedAt)).stream()
                .map(log -> QuoteDetailDto.ReviewLogInfo.builder()
                        .id(log.getId())
                        .action(log.getAction())
                        .fromStatus(log.getFromStatus())
                        .toStatus(log.getToStatus())
                        .operatorId(log.getOperatorId())
                        .comment(log.getComment())
                        .createdAt(log.getCreatedAt())
                        .analysisGeneration(reviewLogAnalysisGeneration(log))
                        .build())
                .toList();
        return QuoteDetailDto.builder().task(task).latestAnalysis(analysisInfo(latest)).drawingFile(drawingFile)
                .drawingPreviews(drawingPreviews).candidates(candidates)
                .schemes(schemes).reviewLogs(logs).timeFeedback(timeFeedbackService.detail(id)).build();
    }

    private Integer reviewLogAnalysisGeneration(ReviewLog log) {
        if (log.getSnapshot() == null || log.getSnapshot().isBlank()) return null;
        try {
            var snapshot = objectMapper.readTree(log.getSnapshot());
            return snapshot != null && snapshot.hasNonNull("analysisGeneration")
                    && snapshot.get("analysisGeneration").canConvertToInt()
                            ? snapshot.get("analysisGeneration").intValue() : null;
        } catch (Exception ignored) {
            return null;
        }
    }

    @Transactional(readOnly = true)
    public List<QuoteDetailDto.SchemeDetail> schemes(String taskId) {
        required(taskId);
        return schemeDetails(taskId);
    }

    private List<QuoteDetailDto.SchemeDetail> schemeDetails(String taskId) {
        return schemeMapper.selectList(Wrappers.<QuoteScheme>lambdaQuery()
                .eq(QuoteScheme::getTaskId, taskId).orderByAsc(QuoteScheme::getCreatedAt)).stream()
                .map(scheme -> QuoteDetailDto.SchemeDetail.builder().scheme(schemeInfo(scheme))
                        .steps(stepMapper.selectList(Wrappers.<QuoteStep>lambdaQuery()
                                .eq(QuoteStep::getSchemeId, scheme.getId()).orderByAsc(QuoteStep::getSeqNo)))
                        .build())
                .toList();
    }

    private QuoteDetailDto.SchemeInfo schemeInfo(QuoteScheme scheme) {
        HistoryPart sourcePart = scheme.getSourcePartId() == null || scheme.getSourcePartId().isBlank()
                ? null : historyPartMapper.selectById(scheme.getSourcePartId());
        return QuoteDetailDto.SchemeInfo.builder()
                .id(scheme.getId())
                .schemeType(scheme.getSchemeType())
                .sourcePartNo(sourcePart == null ? null : sourcePart.getPartNo())
                .sourceDrawingRevision(sourcePart == null ? null : sourcePart.getDrawingRevision())
                .sourceNo(sourcePart == null ? null : sourcePart.getSourceNo())
                .name(scheme.getName())
                .status(scheme.getStatus())
                .totalRunMinutes(scheme.getTotalRunMinutes())
                .totalSetupMinutes(scheme.getTotalSetupMinutes())
                .baseProcessAmount(scheme.getBaseProcessAmount())
                .outsourcingAmount(scheme.getOutsourcingAmount())
                .toolingAmount(scheme.getToolingAmount())
                .inspectionAmount(scheme.getInspectionAmount())
                .processingAmount(scheme.getProcessingAmount())
                .materialAmount(scheme.getMaterialAmount())
                .otherAmount(scheme.getOtherAmount())
                .riskAmount(scheme.getRiskAmount())
                .managementAmount(scheme.getManagementAmount())
                .profitAmount(scheme.getProfitAmount())
                .unitUntaxedAmount(scheme.getUnitUntaxedAmount())
                .untaxedAmount(scheme.getUntaxedAmount())
                .ruleVersion(scheme.getRuleVersion())
                .materialPriceVersion(scheme.getMaterialPriceVersion())
                .build();
    }

    private QuoteDetailDto.AnalysisInfo analysisInfo(AnalysisSnapshot snapshot) {
        if (snapshot == null) return null;
        Map<String, BigDecimal> fieldConfidences = Map.of();
        Map<String, String> fieldSources = Map.of();
        try {
            var normalized = objectMapper.readTree(snapshot.getNormalizedResult());
            if (normalized != null && normalized.hasNonNull("fieldConfidences")) {
                fieldConfidences = objectMapper.convertValue(normalized.get("fieldConfidences"),
                        new TypeReference<Map<String, BigDecimal>>() {});
            }
            if (normalized != null && normalized.hasNonNull("fieldSources")) {
                fieldSources = objectMapper.convertValue(normalized.get("fieldSources"),
                        new TypeReference<Map<String, String>>() {});
            }
        } catch (Exception ignored) {
            // 历史快照格式异常时仍允许查看任务，其原始内容不得透传前端。
        }
        return QuoteDetailDto.AnalysisInfo.builder()
                .id(snapshot.getId())
                .provider(snapshot.getProvider())
                .providerVersion(snapshot.getProviderVersion())
                .confidence(snapshot.getConfidence())
                .status(snapshot.getStatus())
                .errorMessage(snapshot.getErrorMessage())
                .fieldConfidences(fieldConfidences)
                .fieldSources(fieldSources)
                .build();
    }

    private QuoteDetailDto.CandidateHistoryPart candidateHistoryPart(HistoryPart historyPart) {
        if (historyPart == null) return null;
        return QuoteDetailDto.CandidateHistoryPart.builder()
                .id(historyPart.getId())
                .partNo(historyPart.getPartNo())
                .drawingRevision(historyPart.getDrawingRevision())
                .partName(historyPart.getPartName())
                .category(historyPart.getCategory())
                .materialCode(historyPart.getMaterialCode())
                .dimensions(historyPart.getDimensions())
                .sourceNo(historyPart.getSourceNo())
                .historicalPrice(historyPart.getHistoricalPrice())
                .hasDrawing(historyPart.getDrawingFileId() != null
                        && !historyPart.getDrawingFileId().isBlank()
                        && fileService.getById(historyPart.getDrawingFileId()) != null)
                .build();
    }

    private QuoteDetailDto.DrawingFileInfo drawingFileInfo(String fileId) {
        if (fileId == null || fileId.isBlank()) return null;
        SysFile file = fileService.getById(fileId);
        if (file == null) return null;
        return QuoteDetailDto.DrawingFileInfo.builder()
                .originalName(file.getOriginalName())
                .size(file.getSize())
                .contentType(file.getContentType())
                .ext(file.getExt())
                .hash(file.getHash())
                .build();
    }

    public String create(QuoteCreateDto dto) {
        if (dto == null || dto.getQuantity() == null || dto.getQuantity() <= 0) {
            throw new BizException("加工数量必须大于0");
        }
        QuoteTask task = new QuoteTask();
        BeanUtils.copyProperties(dto, task);
        task.setTaskNo(nextTaskNo());
        task.setQuoteType(normalizeQuoteType(dto.getQuoteType(), PROCESSING_ONLY));
        task.setQuoteDate(dto.getQuoteDate() == null ? LocalDate.now() : dto.getQuoteDate());
        task.setExpectedDeliveryDate(dto.getExpectedDeliveryDate());
        task.setMaterialCost(nonNegative(dto.getMaterialCost(), "材料成本"));
        task.setBlankWeightKg(nonNegative(dto.getBlankWeightKg(), "单件毛坯重量"));
        task.setMaterialLossCoefficient(positiveDefault(dto.getMaterialLossCoefficient(), BigDecimal.ONE,
                "材料损耗系数"));
        task.setAnalysisStatus(QuoteAnalysisStatus.DRAFT);
        task.setAnalysisConfidence(BigDecimal.ZERO);
        task.setAnalysisGeneration(0);
        task.setReviewStatus(QuoteReviewStatus.DRAFT);
        task.setVersion(1);
        save(task);
        return task.getId();
    }

    public void updateParameters(String id, QuoteUpdateDto dto, String operatorId) {
        if (dto == null || dto.getQuantity() == null || dto.getQuantity() <= 0) {
            throw new BizException("加工数量必须大于0");
        }
        QuoteTask task = editable(id);
        QuoteAnalysisStatus expectedAnalysisStatus = task.getAnalysisStatus();
        task.setCustomerName(dto.getCustomerName());
        task.setProjectName(dto.getProjectName());
        task.setQuantity(dto.getQuantity());
        task.setQuoteType(normalizeQuoteType(dto.getQuoteType(), task.getQuoteType()));
        task.setQuoteDate(dto.getQuoteDate() == null ? task.getQuoteDate() : dto.getQuoteDate());
        task.setExpectedDeliveryDate(dto.getExpectedDeliveryDate());
        task.setMaterialCost(nonNegative(dto.getMaterialCost(), "材料成本"));
        task.setBlankWeightKg(nonNegative(dto.getBlankWeightKg(), "单件毛坯重量"));
        task.setMaterialLossCoefficient(positiveDefault(dto.getMaterialLossCoefficient(), BigDecimal.ONE,
                "材料损耗系数"));
        task.setRemark(dto.getRemark());
        invalidateCalculations(task);
        updateEditableTask(task, expectedAnalysisStatus);
        recordLog(task, "PARAMETERS_UPDATE", operatorId, "测算参数已修改，报价结果已失效");
    }

    public void attachDrawing(String id, AttachDrawingDto dto, String operatorId) {
        QuoteTask task = editable(id);
        QuoteAnalysisStatus expectedAnalysisStatus = task.getAnalysisStatus();
        if (dto == null || dto.getFileId() == null || dto.getFileId().isBlank()) throw new BizException("文件ID不能为空");
        SysFile file = fileService.getById(dto.getFileId());
        validatePdf(task, file);
        String previousFileId = task.getDrawingFileId();
        task.setDrawingFileId(file.getId());
        task.setAnalysisStatus(QuoteAnalysisStatus.UPLOADED);
        task.setAnalysisConfidence(BigDecimal.ZERO);
        task.setSelectedSchemeId(null);
        task.setSelectedSchemeType(null);
        clearProcessConfirmation(task);
        task.setFinalAmount(null);
        task.setFinalUnitAmount(null);
        updateEditableTask(task, expectedAnalysisStatus);
        analysisService.resetDerivedData(id);
        deleteFileIfUnreferenced(previousFileId, file.getId());
        recordLog(task, previousFileId == null ? "DRAWING_ATTACH" : "DRAWING_REPLACE",
                operatorId, file.getOriginalName());
    }

    public void deleteUnattachedDrawing(String taskId, String fileId) {
        QuoteTask task = required(taskId);
        if (fileId == null || fileId.isBlank()) throw new BizException("文件ID不能为空");
        SysFile file = fileService.getById(fileId);
        if (file == null) return;
        if (!DRAWING_BIZ_TYPE.equals(file.getBizType()) || !Objects.equals(task.getId(), file.getBizId())) {
            throw new BizException("文件业务归属不匹配");
        }
        if (Objects.equals(task.getDrawingFileId(), fileId) || fileReferenceChecker.checkReference(fileId).isPresent()) {
            throw new BizException("文件已被业务引用，不能作为未关联文件清理");
        }
        fileCleanupService.deleteAfterCommit(fileId);
    }

    public int markAnalyzing(String id, String operatorId) {
        QuoteTask task = required(id);
        requireEditableReviewState(task);
        if (task.getDrawingFileId() == null) throw new BizException("请先上传并关联PDF图纸");
        if (task.getAnalysisStatus() == QuoteAnalysisStatus.ANALYZING) return 0;
        if (task.getAnalysisStatus() != QuoteAnalysisStatus.UPLOADED
                && task.getAnalysisStatus() != QuoteAnalysisStatus.NEED_CONFIRM
                && task.getAnalysisStatus() != QuoteAnalysisStatus.ANALYZED
                && task.getAnalysisStatus() != QuoteAnalysisStatus.FAILED) {
            throw new BizException("当前分析状态不能发起图纸分析");
        }
        QuoteAnalysisStatus previousStatus = task.getAnalysisStatus();
        int generation = task.getAnalysisGeneration() == null ? 1 : task.getAnalysisGeneration() + 1;
        var update = Wrappers.<QuoteTask>update()
                .eq("id", task.getId())
                .eq("analysis_status", task.getAnalysisStatus())
                .eq("review_status", task.getReviewStatus())
                .set("analysis_generation", generation)
                .set("analysis_status", QuoteAnalysisStatus.ANALYZING)
                .set("selected_scheme_id", null)
                .set("selected_scheme_type", null)
                .set("process_confirmed_scheme_id", null)
                .set("process_confirmed_by", null)
                .set("process_confirmed_at", null)
                .set("process_confirmation_snapshot_json", null)
                .set("final_amount", null)
                .set("final_unit_amount", null);
        if (task.getAnalysisGeneration() == null) update.isNull("analysis_generation");
        else update.eq("analysis_generation", task.getAnalysisGeneration());
        if (taskMapper.update(null, update) != 1) return 0;
        task.setAnalysisGeneration(generation);
        task.setAnalysisStatus(QuoteAnalysisStatus.ANALYZING);
        task.setSelectedSchemeId(null);
        task.setSelectedSchemeType(null);
        clearProcessConfirmation(task);
        task.setFinalAmount(null);
        task.setFinalUnitAmount(null);
        recordLog(task, "ANALYSIS_START", operatorId, "发起第 " + generation + " 代图纸分析",
                previousStatus.name(), QuoteAnalysisStatus.ANALYZING.name());
        return generation;
    }

    public void cancelAnalysis(String id, String operatorId) {
        QuoteTask task = required(id);
        if (task.getAnalysisStatus() != QuoteAnalysisStatus.ANALYZING) {
            throw new BizException("只有分析中的任务可以取消");
        }
        int generation = task.getAnalysisGeneration() == null ? 1 : task.getAnalysisGeneration();
        QuoteAnalysisStatus nextStatus = task.getDrawingFileId() == null
                ? QuoteAnalysisStatus.DRAFT : QuoteAnalysisStatus.UPLOADED;
        var update = Wrappers.<QuoteTask>update()
                .eq("id", task.getId())
                .eq("analysis_status", QuoteAnalysisStatus.ANALYZING)
                .set("analysis_generation", generation + 1)
                .set("analysis_status", nextStatus);
        if (task.getAnalysisGeneration() == null) update.isNull("analysis_generation");
        else update.eq("analysis_generation", task.getAnalysisGeneration());
        if (taskMapper.update(null, update) != 1) {
            throw new BizException("分析状态已变化，请刷新后重试");
        }
        task.setAnalysisGeneration(generation + 1);
        task.setAnalysisStatus(nextStatus);
        List<AnalysisSnapshot> running = snapshotMapper.selectList(Wrappers.<AnalysisSnapshot>lambdaQuery()
                .eq(AnalysisSnapshot::getTaskId, id)
                .eq(AnalysisSnapshot::getAnalysisGeneration, generation)
                .eq(AnalysisSnapshot::getStatus, "RUNNING"));
        for (AnalysisSnapshot snapshot : running) {
            snapshot.setStatus("CANCELLED");
            snapshotMapper.updateById(snapshot);
        }
        recordLog(task, "ANALYSIS_CANCEL", operatorId, "取消第 " + generation + " 代图纸分析",
                QuoteAnalysisStatus.ANALYZING.name(), nextStatus.name());
    }

    public void updateFeatures(String id, FeatureUpdateDto dto, String operatorId) {
        if (dto == null || dto.getPartNo() == null || dto.getPartNo().isBlank()) {
            throw new BizException("零件号不能为空");
        }
        QuoteTask task = editable(id);
        QuoteAnalysisStatus expectedAnalysisStatus = task.getAnalysisStatus();
        if (task.getAnalysisStatus() != QuoteAnalysisStatus.NEED_CONFIRM
                && task.getAnalysisStatus() != QuoteAnalysisStatus.ANALYZED) {
            throw new BizException("当前分析状态不能确认识别字段");
        }
        dto.setPartNo(dto.getPartNo().trim());
        BeanUtils.copyProperties(dto, task);
        task.setMaterialCost(nonNegative(dto.getMaterialCost(), "材料成本"));
        task.setBlankWeightKg(nonNegative(dto.getBlankWeightKg(), "单件毛坯重量"));
        task.setMaterialLossCoefficient(positiveDefault(dto.getMaterialLossCoefficient(), BigDecimal.ONE,
                "材料损耗系数"));
        task.setAnalysisStatus(QuoteAnalysisStatus.ANALYZED);
        invalidateCalculations(task);
        updateEditableTask(task, expectedAnalysisStatus);
        analysisService.rebuildAfterManualConfirmation(id);
        recordLog(task, "FEATURE_CONFIRM", operatorId, "识别字段已人工确认");
    }

    public void selectCandidate(String taskId, String candidateId, String operatorId) {
        QuoteTask task = editable(taskId);
        requireAnalyzed(task);
        SimilarCandidate selected = candidateMapper.selectById(candidateId);
        if (selected == null || !Objects.equals(selected.getTaskId(), taskId)) throw new BizException("候选零件不存在");
        List<SimilarCandidate> candidates = candidateMapper.selectList(Wrappers.<SimilarCandidate>lambdaQuery()
                .eq(SimilarCandidate::getTaskId, taskId));
        for (SimilarCandidate candidate : candidates) {
            candidate.setSelected(false);
            candidateMapper.updateById(candidate);
        }
        selected.setSelected(true);
        candidateMapper.updateById(selected);
        analysisService.replaceSchemeSource(taskId, selected.getHistoryPartId());
        task.setAnalysisStatus(QuoteAnalysisStatus.ANALYZED);
        task.setSelectedSchemeId(null);
        task.setSelectedSchemeType(null);
        clearProcessConfirmation(task);
        updateEditableTask(task, QuoteAnalysisStatus.ANALYZED);
        recordLog(task, "CANDIDATE_SELECT", operatorId, "选择相似候选：" + selected.getHistoryPartId());
    }

    @Transactional(readOnly = true)
    public List<QuoteDetailDto.CandidateHistoryPart> searchHistory(String keyword) {
        var query = Wrappers.<HistoryPart>lambdaQuery().eq(HistoryPart::getEnabled, true);
        if (keyword != null && !keyword.isBlank()) {
            String value = keyword.trim();
            query.and(w -> w.like(HistoryPart::getPartNo, value)
                    .or().like(HistoryPart::getPartName, value)
                    .or().like(HistoryPart::getSourceNo, value));
        }
        return historyPartMapper.selectList(query.orderByDesc(HistoryPart::getCreatedAt).last("LIMIT 20"))
                .stream().map(this::candidateHistoryPart).toList();
    }

    public void selectHistoryPart(String taskId, String historyPartId, String operatorId) {
        QuoteTask task = editable(taskId);
        requireAnalyzed(task);
        HistoryPart historyPart = historyPartMapper.selectById(historyPartId);
        if (historyPart == null || !Boolean.TRUE.equals(historyPart.getEnabled())) {
            throw new BizException("历史零件不存在或已停用");
        }
        List<SimilarCandidate> candidates = candidateMapper.selectList(Wrappers.<SimilarCandidate>lambdaQuery()
                .eq(SimilarCandidate::getTaskId, taskId).orderByAsc(SimilarCandidate::getRankNo));
        SimilarCandidate selected = candidates.stream()
                .filter(candidate -> Objects.equals(candidate.getHistoryPartId(), historyPartId))
                .findFirst().orElse(null);
        if (selected == null) {
            selected = new SimilarCandidate();
            selected.setTaskId(taskId);
            selected.setHistoryPartId(historyPartId);
            selected.setRankNo(candidates.stream().map(SimilarCandidate::getRankNo)
                    .filter(Objects::nonNull).max(Integer::compareTo).orElse(0) + 1);
            selected.setScore(BigDecimal.ZERO);
            selected.setReasonSnapshot("工艺员人工指定历史零件");
            selected.setSelected(false);
            candidateMapper.insert(selected);
        }
        for (SimilarCandidate candidate : candidates) {
            candidate.setSelected(false);
            candidateMapper.updateById(candidate);
        }
        selected.setSelected(true);
        candidateMapper.updateById(selected);
        analysisService.replaceSchemeSource(taskId, historyPartId);
        task.setAnalysisStatus(QuoteAnalysisStatus.ANALYZED);
        task.setSelectedSchemeId(null);
        task.setSelectedSchemeType(null);
        clearProcessConfirmation(task);
        updateEditableTask(task, QuoteAnalysisStatus.ANALYZED);
        recordLog(task, "HISTORY_SELECT", operatorId, "人工指定历史零件：" + historyPart.getPartNo());
    }

    public void saveSteps(String schemeId, QuoteStepsSaveDto dto, String operatorId) {
        QuoteScheme scheme = requiredScheme(schemeId);
        QuoteTask task = editable(scheme.getTaskId());
        requireAnalyzed(task);
        if (dto == null || dto.getSteps() == null || dto.getSteps().isEmpty()) throw new BizException("工序不能为空");
        Map<String, QuoteStep> existingSteps = new LinkedHashMap<>();
        for (QuoteStep existing : stepMapper.selectList(Wrappers.<QuoteStep>lambdaQuery()
                .eq(QuoteStep::getSchemeId, schemeId))) {
            existingSteps.put(existing.getId(), existing);
        }
        List<QuoteStep> replacementSteps = new ArrayList<>();
        Map<String, Boolean> submittedStepIds = new LinkedHashMap<>();
        int seq = 1;
        for (QuoteStepDto item : dto.getSteps()) {
            if (item == null) throw new BizException("工序不能为空");
            if (item.getProcessName() == null || item.getProcessName().isBlank()) throw new BizException("工序名称不能为空");
            QuoteStep existing = item.getId() == null ? null : existingSteps.get(item.getId());
            if (item.getId() != null && existing == null) throw new BizException("工序不存在或不属于当前方案");
            if (item.getId() != null && submittedStepIds.put(item.getId(), true) != null) {
                throw new BizException("工序不能重复提交");
            }
            QuoteStep step = new QuoteStep();
            BeanUtils.copyProperties(item, step, "id", "seqNo", "runRate", "setupRate");
            step.setSchemeId(schemeId);
            step.setSeqNo(seq++);
            step.setRunMinutes(nonNegative(item.getRunMinutes(), "运行工时"));
            step.setSetupMinutes(nonNegative(item.getSetupMinutes(), "准备工时"));
            step.setMaterialCoefficient(positiveDefault(item.getMaterialCoefficient(), BigDecimal.ONE,
                    "工序材料系数"));
            step.setDifficultyCoefficient(positiveDefault(item.getDifficultyCoefficient(), BigDecimal.ONE,
                    "工序难度系数"));
            step.setAdjustmentCoefficient(positiveDefault(item.getAdjustmentCoefficient(), BigDecimal.ONE,
                    "工序调整系数"));
            step.setRunRate(null);
            step.setSetupRate(null);
            if (existing == null) {
                requireChangeReason(step.getChangeReason());
                step.setSourceType("MANUAL_SUGGESTION");
                step.setConfidence(BigDecimal.ONE);
            } else if (sameStepInput(existing, step)) {
                if ("REVIEW_REQUIRED".equals(existing.getSourceType())) {
                    requireChangeReason(step.getChangeReason());
                    step.setSourceType("MANUAL_CONFIRMED");
                    step.setSourceRefId(existing.getSourceRefId());
                    step.setConfidence(BigDecimal.ONE);
                } else {
                    step.setSourceType(existing.getSourceType());
                    step.setSourceRefId(existing.getSourceRefId());
                    step.setConfidence(existing.getConfidence());
                }
            } else {
                requireChangeReason(step.getChangeReason());
                step.setSourceType("MANUAL_CONFIRMED");
                step.setSourceRefId(existing.getSourceRefId());
                step.setConfidence(BigDecimal.ONE);
            }
            replacementSteps.add(step);
        }
        Map<String, String> removedReasons = new LinkedHashMap<>();
        if (dto.getRemovedSteps() != null) {
            for (QuoteStepsSaveDto.RemovedStep removed : dto.getRemovedSteps()) {
                if (removed == null || removed.getId() == null || removed.getId().isBlank()) {
                    throw new BizException("删除工序ID不能为空");
                }
                requireChangeReason(removed.getReason());
                if (!existingSteps.containsKey(removed.getId())) throw new BizException("删除工序不存在或不属于当前方案");
                if (submittedStepIds.containsKey(removed.getId())) throw new BizException("同一工序不能同时保存和删除");
                if (removedReasons.put(removed.getId(), removed.getReason().trim()) != null) {
                    throw new BizException("删除工序不能重复提交");
                }
            }
        }
        for (String existingId : existingSteps.keySet()) {
            if (!submittedStepIds.containsKey(existingId) && !removedReasons.containsKey(existingId)) {
                throw new BizException("删除已有工序必须填写删除原因");
            }
        }
        List<String> removedDescriptions = new ArrayList<>();
        for (Map.Entry<String, String> removed : removedReasons.entrySet()) {
            QuoteStep existing = existingSteps.get(removed.getKey());
            existing.setSourceType("MANUAL_REMOVED");
            existing.setChangeReason(removed.getValue());
            existing.setConfidence(BigDecimal.ONE);
            stepMapper.updateById(existing);
            removedDescriptions.add(existing.getProcessName() + "（" + removed.getValue() + "）");
        }
        stepMapper.delete(Wrappers.<QuoteStep>lambdaQuery().eq(QuoteStep::getSchemeId, schemeId));
        for (QuoteStep step : replacementSteps) {
            stepMapper.insert(step);
        }
        resetCalculatedAmounts(scheme);
        schemeMapper.updateById(scheme);
        task.setSelectedSchemeId(null);
        task.setSelectedSchemeType(null);
        clearProcessConfirmation(task);
        task.setFinalAmount(null);
        task.setFinalUnitAmount(null);
        updateEditableTask(task, QuoteAnalysisStatus.ANALYZED);
        String comment = "方案工序已修改：" + scheme.getName();
        if (!removedDescriptions.isEmpty()) comment += "；删除：" + String.join("、", removedDescriptions);
        recordLog(task, "STEPS_UPDATE", operatorId, comment);
    }

    public void updateSchemeCosts(String schemeId, SchemeCostsDto dto, String operatorId) {
        QuoteScheme scheme = requiredScheme(schemeId);
        QuoteTask task = editable(scheme.getTaskId());
        requireAnalyzed(task);
        if (dto == null) throw new BizException("方案费用不能为空");
        scheme.setOutsourcingAmount(nonNegative(dto.getOutsourcingAmount(), "外协费"));
        scheme.setToolingAmount(nonNegative(dto.getToolingAmount(), "工装刀具分摊"));
        scheme.setInspectionAmount(nonNegative(dto.getInspectionAmount(), "检验费"));
        scheme.setOtherAmount(nonNegative(dto.getOtherAmount(), "其他费用"));
        resetCalculatedAmounts(scheme);
        schemeMapper.updateById(scheme);
        task.setSelectedSchemeId(null);
        task.setSelectedSchemeType(null);
        clearProcessConfirmation(task);
        task.setFinalAmount(null);
        task.setFinalUnitAmount(null);
        updateEditableTask(task, QuoteAnalysisStatus.ANALYZED);
        recordLog(task, "COSTS_UPDATE", operatorId, "方案费用已修改：" + scheme.getName());
    }

    public QuoteScheme calculate(String schemeId, String operatorId) {
        QuoteScheme scheme = requiredScheme(schemeId);
        QuoteTask task = editable(scheme.getTaskId());
        requireAnalyzed(task);
        requireStepsConfirmed(schemeId);
        QuoteScheme calculated = pricingService.calculate(task, scheme);
        recordLog(task, "CALCULATE", operatorId,
                "计算报价方案：" + scheme.getName() + "，未税总价=" + calculated.getUntaxedAmount());
        return calculated;
    }

    public void chooseScheme(String taskId, String schemeId, String operatorId) {
        QuoteTask task = editable(taskId);
        requireAnalyzed(task);
        QuoteScheme scheme = requiredScheme(schemeId);
        if (!Objects.equals(scheme.getTaskId(), taskId)) throw new BizException("方案不属于当前任务");
        if (!"CALCULATED".equals(scheme.getStatus())) throw new BizException("请先完成方案计算");
        requireStepsConfirmed(schemeId);
        if (!Objects.equals(task.getSelectedSchemeId(), schemeId)) clearProcessConfirmation(task);
        task.setSelectedSchemeId(schemeId);
        task.setSelectedSchemeType(scheme.getSchemeType());
        updateEditableTask(task, QuoteAnalysisStatus.ANALYZED);
        recordLog(task, "SCHEME_SELECT", operatorId, "选择报价方案：" + scheme.getName());
    }

    public void confirmProcess(String taskId, String schemeId, String operatorId) {
        QuoteTask task = editable(taskId);
        requireAnalyzed(task);
        if (operatorId == null || operatorId.isBlank()) throw new BizException("工艺确认人不能为空");
        QuoteScheme scheme = requiredScheme(schemeId);
        if (!Objects.equals(scheme.getTaskId(), taskId)) throw new BizException("方案不属于当前任务");
        if (!Objects.equals(task.getSelectedSchemeId(), schemeId)) throw new BizException("请先选择当前报价方案");
        if (!"CALCULATED".equals(scheme.getStatus())) throw new BizException("所选方案尚未计算");
        requireStepsConfirmed(schemeId);
        String confirmationSnapshot = processConfirmationSnapshot(task, scheme);
        Timestamp confirmedAt = Timestamp.valueOf(LocalDateTime.now());
        int updated = taskMapper.update(null, Wrappers.<QuoteTask>update()
                .eq("id", taskId)
                .eq("analysis_status", QuoteAnalysisStatus.ANALYZED)
                .eq("review_status", task.getReviewStatus())
                .eq("selected_scheme_id", schemeId)
                .set("process_confirmed_scheme_id", schemeId)
                .set("process_confirmed_by", operatorId)
                .set("process_confirmed_at", confirmedAt)
                .set("process_confirmation_snapshot_json", confirmationSnapshot));
        if (updated != 1) throw new BizException("任务状态已变化，请刷新后重试");
        task.setProcessConfirmedSchemeId(schemeId);
        task.setProcessConfirmedBy(operatorId);
        task.setProcessConfirmedAt(confirmedAt);
        task.setProcessConfirmationSnapshotJson(confirmationSnapshot);
        recordLog(task, "PROCESS_CONFIRM", operatorId, "工艺方案已确认：" + scheme.getName());
    }

    public void submit(String id, String operatorId) {
        QuoteTask task = editable(id);
        requireAnalyzed(task);
        if (task.getSelectedSchemeId() == null) throw new BizException("请选择并计算报价方案");
        QuoteScheme scheme = requiredScheme(task.getSelectedSchemeId());
        if (!"CALCULATED".equals(scheme.getStatus())) throw new BizException("所选方案尚未计算");
        requireStepsConfirmed(scheme.getId());
        requireProcessConfirmation(task, scheme);
        transition(task, QuoteReviewStatus.PENDING_REVIEW, "SUBMIT", operatorId, null,
                wrapper -> wrapper.eq("analysis_status", QuoteAnalysisStatus.ANALYZED)
                        .eq("selected_scheme_id", task.getSelectedSchemeId())
                        .eq("process_confirmed_scheme_id", task.getProcessConfirmedSchemeId())
                        .eq("process_confirmed_by", task.getProcessConfirmedBy())
                        .eq("process_confirmed_at", task.getProcessConfirmedAt()),
                null);
    }

    public void review(String id, ReviewDto dto, String operatorId) {
        QuoteTask task = required(id);
        if (task.getReviewStatus() != QuoteReviewStatus.PENDING_REVIEW) throw new BizException("只有待审核报价可以审核");
        if (dto == null || dto.getApproved() == null) throw new BizException("审核结果不能为空");
        boolean approved = Boolean.TRUE.equals(dto.getApproved());
        if (!approved && (dto.getComment() == null || dto.getComment().isBlank())) throw new BizException("驳回时必须填写原因");
        transition(task, approved ? QuoteReviewStatus.APPROVED : QuoteReviewStatus.REJECTED,
                approved ? "APPROVE" : "REJECT", operatorId, dto.getComment());
    }

    public void withdraw(String id, String operatorId) {
        QuoteTask task = required(id);
        if (task.getReviewStatus() != QuoteReviewStatus.PENDING_REVIEW) {
            throw new BizException("只有待审核报价可以撤回");
        }
        transition(task, QuoteReviewStatus.DRAFT, "WITHDRAW", operatorId, null);
    }

    public void finalizeQuote(String id, String operatorId) {
        QuoteTask task = required(id);
        if (task.getReviewStatus() != QuoteReviewStatus.APPROVED) throw new BizException("只有审核通过的报价可以定稿");
        QuoteScheme scheme = requiredScheme(task.getSelectedSchemeId());
        if (!"CALCULATED".equals(scheme.getStatus())) throw new BizException("所选方案尚未计算");
        requireStepsConfirmed(scheme.getId());
        scheme.setStatus("FINALIZED");
        schemeMapper.updateById(scheme);
        transition(task, QuoteReviewStatus.FINALIZED, "FINALIZE", operatorId, null,
                wrapper -> wrapper.set("final_amount", scheme.getUntaxedAmount())
                        .set("final_unit_amount", scheme.getUnitUntaxedAmount()),
                updated -> {
                    updated.setFinalAmount(scheme.getUntaxedAmount());
                    updated.setFinalUnitAmount(scheme.getUnitUntaxedAmount());
                });
        try {
            scheme.setSnapshotJson(objectMapper.writeValueAsString(detail(id)));
        } catch (Exception e) {
            throw new BizException("生成报价快照失败");
        }
        schemeMapper.updateById(scheme);
        supersedeSourceVersion(task, operatorId);
    }

    public void voidQuote(String id, String operatorId, String comment) {
        QuoteTask task = required(id);
        if (task.getReviewStatus() != QuoteReviewStatus.FINALIZED) throw new BizException("只有已定稿报价可以作废");
        if (comment == null || comment.isBlank()) throw new BizException("作废原因不能为空");
        transition(task, QuoteReviewStatus.VOIDED, "VOID", operatorId, comment);
    }

    public String archiveHistory(String id, String operatorId) {
        QuoteTask task = required(id);
        if (task.getReviewStatus() != QuoteReviewStatus.FINALIZED) {
            throw new BizException("只有已定稿报价可以沉淀历史样本");
        }
        HistoryPart existing = historyPartMapper.selectOne(Wrappers.<HistoryPart>lambdaQuery()
                .eq(HistoryPart::getSourceTaskId, id).last("LIMIT 1"));
        if (existing != null) throw new BizException("当前报价已沉淀历史样本");
        QuoteScheme scheme = requiredScheme(task.getSelectedSchemeId());
        HistoryPart history = new HistoryPart();
        history.setPartNo(task.getPartNo());
        history.setDrawingRevision(task.getDrawingRevision());
        history.setPartName(task.getPartName());
        history.setCategory(task.getCategory());
        history.setMaterialCode(task.getMaterialCode());
        history.setDimensions(task.getDimensions());
        history.setDrawingFileId(task.getDrawingFileId());
        history.setSourceNo(task.getTaskNo());
        history.setSourceTaskId(task.getId());
        history.setHistoricalPrice(scheme.getUnitUntaxedAmount());
        history.setEnabled(true);
        try {
            historyPartMapper.insert(history);
        } catch (DuplicateKeyException exception) {
            if (causedByConstraint(exception, "uk_est_history_part_revision")) {
                throw new BizException("同零件号/版次已有有效历史，请先修订或停用现有历史记录");
            }
            if (!causedByConstraint(exception, "uk_est_history_source_task")) {
                throw new BizException("历史样本唯一性冲突，请刷新后重试");
            }
            throw new BizException("当前报价已沉淀历史样本");
        }
        List<QuoteStep> steps = stepMapper.selectList(Wrappers.<QuoteStep>lambdaQuery()
                .eq(QuoteStep::getSchemeId, scheme.getId()).orderByAsc(QuoteStep::getSeqNo));
        for (QuoteStep source : steps) {
            HistoryStep step = new HistoryStep();
            step.setHistoryPartId(history.getId());
            step.setSeqNo(source.getSeqNo());
            step.setProcessName(source.getProcessName());
            step.setMachineClass(source.getMachineClass());
            step.setEquipmentCode(source.getEquipmentCode());
            step.setRunMinutes(source.getRunMinutes());
            step.setSetupMinutes(source.getSetupMinutes());
            step.setHistoricalUnitPrice(nvl(source.getAmount()).divide(
                    BigDecimal.valueOf(task.getQuantity()), 4, RoundingMode.HALF_UP));
            historyStepMapper.insert(step);
        }
        recordLog(task, "ARCHIVE_HISTORY", operatorId, "沉淀历史样本");
        return history.getId();
    }

    public String copyVersion(String id, String operatorId) {
        QuoteTask source = required(id);
        if (source.getReviewStatus() != QuoteReviewStatus.FINALIZED) {
            throw new BizException("只有已定稿报价可以复制新版本");
        }
        QuoteTask activeChild = taskMapper.selectOne(Wrappers.<QuoteTask>lambdaQuery()
                .eq(QuoteTask::getSourceTaskId, source.getId())
                .ne(QuoteTask::getReviewStatus, QuoteReviewStatus.VOIDED).last("LIMIT 1"));
        if (activeChild != null) {
            throw new BizException("当前报价已有活动的新版本，请先处理后再复制");
        }
        AnalysisSnapshot sourceSnapshot = snapshotMapper.selectOne(Wrappers.<AnalysisSnapshot>lambdaQuery()
                .eq(AnalysisSnapshot::getTaskId, source.getId())
                .eq(AnalysisSnapshot::getStatus, "SUCCESS")
                .orderByDesc(AnalysisSnapshot::getCreatedAt).last("LIMIT 1"));
        if (sourceSnapshot == null) throw new BizException("源报价缺少成功的图纸分析快照，不能复制新版本");
        int analysisGeneration = sourceSnapshot.getAnalysisGeneration() != null
                ? sourceSnapshot.getAnalysisGeneration()
                : source.getAnalysisGeneration() == null ? 0 : source.getAnalysisGeneration();
        QuoteTask target = new QuoteTask();
        BeanUtils.copyProperties(source, target, "id", "taskNo", "analysisStatus", "reviewStatus",
                "analysisGeneration", "selectedSchemeId", "finalAmount", "finalUnitAmount", "version",
                "processConfirmedSchemeId", "processConfirmedBy", "processConfirmedAt",
                "processConfirmationSnapshotJson",
                "createdBy", "createdId", "createdAt",
                "updatedBy", "updatedId", "updatedAt", "deleted");
        target.setTaskNo(nextTaskNo());
        target.setAnalysisStatus(QuoteAnalysisStatus.ANALYZED);
        target.setReviewStatus(QuoteReviewStatus.DRAFT);
        target.setAnalysisGeneration(analysisGeneration);
        target.setSelectedSchemeType(null);
        clearProcessConfirmation(target);
        target.setVersion(source.getVersion() == null ? 2 : source.getVersion() + 1);
        target.setSourceTaskId(source.getId());
        save(target);
        AnalysisSnapshot targetSnapshot = new AnalysisSnapshot();
        BeanUtils.copyProperties(sourceSnapshot, targetSnapshot, "id", "taskId", "analysisGeneration",
                "createdBy", "createdId", "createdAt", "updatedBy", "updatedId", "updatedAt",
                "deleted", "isDeleted");
        targetSnapshot.setTaskId(target.getId());
        targetSnapshot.setAnalysisGeneration(analysisGeneration);
        targetSnapshot.setStatus("SUCCESS");
        snapshotMapper.insert(targetSnapshot);
        copyCandidatesAndSchemes(source, target);
        recordLog(source, "VERSION_COPY", operatorId, "复制新版本：" + target.getTaskNo());
        recordLog(target, "VERSION_CREATE", operatorId, "由报价 " + source.getTaskNo() + " 创建新版本");
        return target.getId();
    }

    public void deleteDraft(String id) {
        QuoteTask task = required(id);
        if (task.getReviewStatus() != QuoteReviewStatus.DRAFT) {
            throw new BizException("只有未提交审核的草稿可以删除");
        }
        if (task.getAnalysisStatus() == QuoteAnalysisStatus.ANALYZING) {
            throw new BizException("分析中的任务请先取消分析");
        }
        List<QuoteScheme> schemes = schemeMapper.selectList(Wrappers.<QuoteScheme>lambdaQuery()
                .eq(QuoteScheme::getTaskId, id));
        for (QuoteScheme scheme : schemes) {
            stepMapper.delete(Wrappers.<QuoteStep>lambdaQuery().eq(QuoteStep::getSchemeId, scheme.getId()));
            schemeMapper.deleteById(scheme.getId());
        }
        candidateMapper.delete(Wrappers.<SimilarCandidate>lambdaQuery().eq(SimilarCandidate::getTaskId, id));
        snapshotMapper.delete(Wrappers.<AnalysisSnapshot>lambdaQuery().eq(AnalysisSnapshot::getTaskId, id));
        analysisService.clearPreviews(id);
        reviewLogMapper.delete(Wrappers.<ReviewLog>lambdaQuery().eq(ReviewLog::getTaskId, id));
        removeById(task);
        deleteFileIfUnreferenced(task.getDrawingFileId(), null);
    }

    public void deleteCreationDraft(String id, String operatorId) {
        QuoteTask task = taskMapper.selectOne(Wrappers.<QuoteTask>lambdaQuery()
                .eq(QuoteTask::getId, id).last("FOR UPDATE"));
        if (task == null) throw new BizException("测算任务不存在");
        if (operatorId == null || operatorId.isBlank() || !Objects.equals(task.getCreatedId(), operatorId)) {
            throw new BizException("只能清理当前账号刚创建的测算任务");
        }
        boolean pristineDraft = task.getReviewStatus() == QuoteReviewStatus.DRAFT
                && task.getAnalysisStatus() == QuoteAnalysisStatus.DRAFT
                && (task.getAnalysisGeneration() == null || task.getAnalysisGeneration() == 0)
                && (task.getDrawingFileId() == null || task.getDrawingFileId().isBlank())
                && task.getSelectedSchemeId() == null
                && task.getFinalAmount() == null
                && task.getFinalUnitAmount() == null;
        if (!pristineDraft) {
            throw new BizException("当前任务已产生业务数据，不能作为创建失败补偿删除");
        }
        List<SysFile> uploadedFiles = fileService.list(Wrappers.<SysFile>lambdaQuery()
                .eq(SysFile::getBizType, DRAWING_BIZ_TYPE)
                .eq(SysFile::getBizId, task.getId()));
        for (SysFile uploadedFile : uploadedFiles) {
            deleteFileIfUnreferenced(uploadedFile.getId(), null);
        }
        deleteDraft(id);
    }

    private void deleteFileIfUnreferenced(String fileId, String retainedFileId) {
        if (fileId == null || fileId.isBlank() || Objects.equals(fileId, retainedFileId)) return;
        if (fileReferenceChecker.checkReference(fileId).isEmpty()) fileCleanupService.deleteAfterCommit(fileId);
    }

    @Transactional(readOnly = true)
    public SysFile drawingFile(String id) {
        QuoteTask task = required(id);
        if (task.getDrawingFileId() == null) throw new BizException("任务尚未上传PDF图纸");
        SysFile file = fileService.getById(task.getDrawingFileId());
        if (file == null) throw new BizException("PDF图纸文件不存在");
        return file;
    }

    @Transactional(readOnly = true)
    public SysFile drawingPreviewFile(String id, int pageNo) {
        if (pageNo <= 0) throw new BizException("图纸页码必须大于0");
        QuoteTask task = required(id);
        if (task.getDrawingFileId() == null) throw new BizException("任务尚未上传PDF图纸");
        DrawingPreview preview = previewService.requiredPage(id, task.getDrawingFileId(), pageNo);
        SysFile file = fileService.getById(preview.getPreviewFileId());
        if (file == null || !DrawingPreviewService.PREVIEW_BIZ_TYPE.equals(file.getBizType())
                || !Objects.equals(id, file.getBizId())) {
            throw new BizException("图纸页面预览文件不存在或业务归属不匹配");
        }
        return file;
    }

    @Transactional(readOnly = true)
    public SysFile candidateDrawingFile(String taskId, String candidateId) {
        required(taskId);
        SimilarCandidate candidate = candidateMapper.selectById(candidateId);
        if (candidate == null) throw new BizException("历史候选不存在");
        if (!Objects.equals(taskId, candidate.getTaskId())) {
            throw new BizException("历史候选不属于当前任务");
        }
        HistoryPart historyPart = historyPartMapper.selectById(candidate.getHistoryPartId());
        if (historyPart == null) throw new BizException("历史零件不存在");
        if (historyPart.getDrawingFileId() == null || historyPart.getDrawingFileId().isBlank()) {
            throw new BizException("历史零件尚未关联图纸");
        }
        SysFile file = fileService.getById(historyPart.getDrawingFileId());
        if (file == null) throw new BizException("历史零件图纸文件不存在");
        return file;
    }

    public byte[] exportCsv(String id, String operatorId) {
        QuoteTask task = required(id);
        if (task.getReviewStatus() != QuoteReviewStatus.FINALIZED) {
            throw new BizException("只有已定稿报价可以导出");
        }
        QuoteScheme scheme = requiredScheme(task.getSelectedSchemeId());
        List<QuoteStep> steps = stepMapper.selectList(Wrappers.<QuoteStep>lambdaQuery()
                .eq(QuoteStep::getSchemeId, scheme.getId()).orderByAsc(QuoteStep::getSeqNo));
        StringBuilder csv = new StringBuilder("\uFEFF");
        csv.append("任务编号,客户,项目,零件号,图纸版次,零件名称,材料,数量,报价类型,报价日期,版本,规则版本,材料价格版本,未税单价,未税总价\r\n")
                .append(csv(task.getTaskNo())).append(',').append(csv(task.getCustomerName())).append(',')
                .append(csv(task.getProjectName())).append(',')
                .append(csv(task.getPartNo())).append(',').append(csv(task.getDrawingRevision())).append(',')
                .append(csv(task.getPartName())).append(',').append(csv(task.getMaterialCode())).append(',')
                .append(task.getQuantity()).append(',').append(csv(task.getQuoteType())).append(',')
                .append(csv(task.getQuoteDate() == null ? null : task.getQuoteDate().toString())).append(',')
                .append(task.getVersion()).append(',').append(csv(scheme.getRuleVersion())).append(',')
                .append(csv(scheme.getMaterialPriceVersion())).append(',')
                .append(scheme.getUnitUntaxedAmount()).append(',')
                .append(scheme.getUntaxedAmount()).append("\r\n\r\n")
                .append("费用项,基础工序费,外协费,工装刀具分摊,检验费,加工费合计,材料费,其他费用,风险费,管理费,利润,未税总价\r\n")
                .append("金额,").append(nvl(scheme.getBaseProcessAmount())).append(',')
                .append(nvl(scheme.getOutsourcingAmount())).append(',')
                .append(nvl(scheme.getToolingAmount())).append(',')
                .append(nvl(scheme.getInspectionAmount())).append(',')
                .append(nvl(scheme.getProcessingAmount())).append(',')
                .append(nvl(scheme.getMaterialAmount())).append(',')
                .append(nvl(scheme.getOtherAmount())).append(',')
                .append(nvl(scheme.getRiskAmount())).append(',')
                .append(nvl(scheme.getManagementAmount())).append(',')
                .append(nvl(scheme.getProfitAmount())).append(',')
                .append(nvl(scheme.getUntaxedAmount())).append("\r\n\r\n")
                .append("序号,工序,设备编码,设备分类,运行分钟/件,准备分钟/批,材料系数,难度系数,人工调整系数,变更规则编号,运行费率/小时,准备费率/小时,运行费用,准备费用,费率版本,来源,调整原因,置信度,金额\r\n");
        for (QuoteStep step : steps) {
            csv.append(step.getSeqNo()).append(',').append(csv(step.getProcessName())).append(',')
                    .append(csv(step.getEquipmentCode())).append(',').append(csv(step.getMachineClass())).append(',')
                    .append(nvl(step.getRunMinutes())).append(',')
                    .append(nvl(step.getSetupMinutes())).append(',')
                    .append(nvl(step.getMaterialCoefficient())).append(',')
                    .append(nvl(step.getDifficultyCoefficient())).append(',')
                    .append(nvl(step.getAdjustmentCoefficient())).append(',')
                    .append(csv(step.getChangeRuleCode())).append(',')
                    .append(nvl(step.getRunRate())).append(',')
                    .append(nvl(step.getSetupRate())).append(',')
                    .append(nvl(step.getRunCost())).append(',')
                    .append(nvl(step.getSetupCost())).append(',')
                    .append(csv(step.getRateVersion())).append(',')
                    .append(csv(step.getSourceType())).append(',').append(csv(step.getChangeReason())).append(',')
                    .append(step.getConfidence() == null ? "" : step.getConfidence()).append(',')
                    .append(nvl(step.getAmount())).append("\r\n");
        }
        byte[] content = csv.toString().getBytes(StandardCharsets.UTF_8);
        recordLog(task, "EXPORT", operatorId, "导出正式报价CSV");
        fileService.upload(content, task.getTaskNo() + "-加工报价.csv", "text/csv;charset=UTF-8",
                EXPORT_BIZ_TYPE, task.getId());
        return content;
    }

    private void transition(QuoteTask task, QuoteReviewStatus target, String action, String operatorId,
            String comment) {
        transition(task, target, action, operatorId, comment, null, null);
    }

    private void transition(QuoteTask task, QuoteReviewStatus target, String action, String operatorId,
            String comment, Consumer<UpdateWrapper<QuoteTask>> extraUpdates,
            Consumer<QuoteTask> successfulUpdate) {
        QuoteReviewStatus from = task.getReviewStatus();
        UpdateWrapper<QuoteTask> wrapper = Wrappers.<QuoteTask>update()
                .eq("id", task.getId())
                .eq("review_status", from)
                .set("review_status", target);
        if (extraUpdates != null) extraUpdates.accept(wrapper);
        if (taskMapper.update(null, wrapper) != 1) {
            throw new BizException("任务状态已变化，请刷新后重试");
        }
        task.setReviewStatus(target);
        if (successfulUpdate != null) successfulUpdate.accept(task);
        recordLog(task, action, operatorId, comment, from == null ? null : from.name(), target.name());
    }

    private void supersedeSourceVersion(QuoteTask task, String operatorId) {
        if (task.getSourceTaskId() == null || task.getSourceTaskId().isBlank()) return;
        QuoteTask source = taskMapper.selectById(task.getSourceTaskId());
        if (source == null) throw new BizException("源报价版本不存在");
        if (source.getReviewStatus() == QuoteReviewStatus.VOIDED) return;
        if (source.getReviewStatus() != QuoteReviewStatus.FINALIZED) {
            throw new BizException("源报价版本状态已变化，请刷新后重试");
        }
        transition(source, QuoteReviewStatus.VOIDED, "SUPERSEDED", operatorId, "被新版本取代");
    }

    private void recordLog(QuoteTask task, String action, String operatorId, String comment) {
        String status = task.getReviewStatus() == null ? null : task.getReviewStatus().name();
        recordLog(task, action, operatorId, comment, status, status);
    }

    private void recordLog(QuoteTask task, String action, String operatorId, String comment,
            String fromStatus, String toStatus) {
        ReviewLog log = new ReviewLog();
        log.setTaskId(task.getId());
        log.setAction(action);
        log.setFromStatus(fromStatus);
        log.setToStatus(toStatus);
        log.setOperatorId(operatorId);
        log.setComment(comment);
        log.setSnapshot(reviewSnapshot(task));
        reviewLogMapper.insert(log);
    }

    private void invalidateCalculations(QuoteTask task) {
        List<QuoteScheme> schemes = schemeMapper.selectList(Wrappers.<QuoteScheme>lambdaQuery()
                .eq(QuoteScheme::getTaskId, task.getId()));
        for (QuoteScheme scheme : schemes) {
            resetCalculatedAmounts(scheme);
            schemeMapper.updateById(scheme);
            List<QuoteStep> steps = stepMapper.selectList(Wrappers.<QuoteStep>lambdaQuery()
                    .eq(QuoteStep::getSchemeId, scheme.getId()));
            for (QuoteStep step : steps) {
                step.setRunRate(null);
                step.setSetupRate(null);
                step.setRateVersion(null);
                step.setRunCost(BigDecimal.ZERO);
                step.setSetupCost(BigDecimal.ZERO);
                step.setAmount(BigDecimal.ZERO);
                stepMapper.updateById(step);
            }
        }
        task.setSelectedSchemeId(null);
        task.setSelectedSchemeType(null);
        clearProcessConfirmation(task);
        task.setFinalAmount(null);
        task.setFinalUnitAmount(null);
    }

    private void copyCandidatesAndSchemes(QuoteTask source, QuoteTask target) {
        List<SimilarCandidate> candidates = candidateMapper.selectList(Wrappers.<SimilarCandidate>lambdaQuery()
                .eq(SimilarCandidate::getTaskId, source.getId()).orderByAsc(SimilarCandidate::getRankNo));
        for (SimilarCandidate sourceCandidate : candidates) {
            SimilarCandidate targetCandidate = new SimilarCandidate();
            BeanUtils.copyProperties(sourceCandidate, targetCandidate, "id", "taskId", "createdBy", "createdId",
                    "createdAt", "updatedBy", "updatedId", "updatedAt", "deleted");
            targetCandidate.setTaskId(target.getId());
            candidateMapper.insert(targetCandidate);
        }
        List<QuoteScheme> schemes = schemeMapper.selectList(Wrappers.<QuoteScheme>lambdaQuery()
                .eq(QuoteScheme::getTaskId, source.getId()).orderByAsc(QuoteScheme::getCreatedAt));
        for (QuoteScheme sourceScheme : schemes) {
            QuoteScheme targetScheme = new QuoteScheme();
            BeanUtils.copyProperties(sourceScheme, targetScheme, "id", "taskId", "status", "totalRunMinutes",
                    "totalSetupMinutes", "baseProcessAmount", "processingAmount", "materialAmount", "riskAmount",
                    "managementAmount", "profitAmount", "unitUntaxedAmount", "untaxedAmount", "ruleVersion",
                    "materialPriceVersion", "pricingSnapshotJson", "snapshotJson", "createdBy", "createdId",
                    "createdAt", "updatedBy", "updatedId", "updatedAt", "deleted");
            targetScheme.setTaskId(target.getId());
            targetScheme.setStatus("DRAFT");
            targetScheme.setTotalRunMinutes(BigDecimal.ZERO);
            targetScheme.setTotalSetupMinutes(BigDecimal.ZERO);
            targetScheme.setBaseProcessAmount(BigDecimal.ZERO);
            targetScheme.setProcessingAmount(BigDecimal.ZERO);
            targetScheme.setMaterialAmount(BigDecimal.ZERO);
            targetScheme.setRiskAmount(BigDecimal.ZERO);
            targetScheme.setManagementAmount(BigDecimal.ZERO);
            targetScheme.setProfitAmount(BigDecimal.ZERO);
            targetScheme.setUnitUntaxedAmount(BigDecimal.ZERO);
            targetScheme.setUntaxedAmount(BigDecimal.ZERO);
            schemeMapper.insert(targetScheme);
            List<QuoteStep> steps = stepMapper.selectList(Wrappers.<QuoteStep>lambdaQuery()
                    .eq(QuoteStep::getSchemeId, sourceScheme.getId()).orderByAsc(QuoteStep::getSeqNo));
            for (QuoteStep sourceStep : steps) {
                QuoteStep targetStep = new QuoteStep();
                BeanUtils.copyProperties(sourceStep, targetStep, "id", "schemeId", "runRate", "setupRate",
                        "rateVersion", "runCost", "setupCost", "amount", "createdBy", "createdId", "createdAt",
                        "updatedBy", "updatedId", "updatedAt", "deleted");
                targetStep.setSchemeId(targetScheme.getId());
                targetStep.setRunCost(BigDecimal.ZERO);
                targetStep.setSetupCost(BigDecimal.ZERO);
                targetStep.setAmount(BigDecimal.ZERO);
                stepMapper.insert(targetStep);
            }
        }
    }

    private String reviewSnapshot(QuoteTask task) {
        try {
            Map<String, Object> snapshot = new LinkedHashMap<>();
            snapshot.put("taskId", task.getId());
            snapshot.put("taskNo", task.getTaskNo());
            snapshot.put("customerName", task.getCustomerName());
            snapshot.put("projectName", task.getProjectName());
            snapshot.put("partNo", task.getPartNo());
            snapshot.put("drawingRevision", task.getDrawingRevision());
            snapshot.put("partName", task.getPartName());
            snapshot.put("category", task.getCategory());
            snapshot.put("materialCode", task.getMaterialCode());
            snapshot.put("materialName", task.getMaterialName());
            snapshot.put("dimensions", task.getDimensions());
            snapshot.put("toleranceRequirements", task.getToleranceRequirements());
            snapshot.put("surfaceRoughness", task.getSurfaceRoughness());
            snapshot.put("surfaceTreatment", task.getSurfaceTreatment());
            snapshot.put("structureFeatures", task.getStructureFeatures());
            snapshot.put("technicalRequirements", task.getTechnicalRequirements());
            snapshot.put("analysisStatus", task.getAnalysisStatus());
            snapshot.put("analysisGeneration", task.getAnalysisGeneration());
            snapshot.put("analysisConfidence", task.getAnalysisConfidence());
            snapshot.put("reviewStatus", task.getReviewStatus());
            snapshot.put("quantity", task.getQuantity());
            snapshot.put("quoteType", task.getQuoteType());
            snapshot.put("quoteDate", task.getQuoteDate());
            snapshot.put("expectedDeliveryDate", task.getExpectedDeliveryDate());
            snapshot.put("drawingFileId", task.getDrawingFileId());
            snapshot.put("materialCost", task.getMaterialCost());
            snapshot.put("blankWeightKg", task.getBlankWeightKg());
            snapshot.put("materialLossCoefficient", task.getMaterialLossCoefficient());
            snapshot.put("selectedSchemeId", task.getSelectedSchemeId());
            snapshot.put("selectedSchemeType", task.getSelectedSchemeType());
            snapshot.put("processConfirmedSchemeId", task.getProcessConfirmedSchemeId());
            snapshot.put("processConfirmedBy", task.getProcessConfirmedBy());
            snapshot.put("processConfirmedAt", task.getProcessConfirmedAt());
            snapshot.put("finalAmount", task.getFinalAmount());
            snapshot.put("finalUnitAmount", task.getFinalUnitAmount());
            snapshot.put("version", task.getVersion());
            snapshot.put("sourceTaskId", task.getSourceTaskId());
            AnalysisSnapshot analysis = snapshotMapper.selectOne(Wrappers.<AnalysisSnapshot>lambdaQuery()
                    .eq(AnalysisSnapshot::getTaskId, task.getId())
                    .orderByDesc(AnalysisSnapshot::getCreatedAt).last("LIMIT 1"));
            if (analysis != null) {
                Map<String, Object> analysisRef = new LinkedHashMap<>();
                analysisRef.put("id", analysis.getId());
                analysisRef.put("fileId", analysis.getFileId());
                analysisRef.put("generation", analysis.getAnalysisGeneration());
                analysisRef.put("provider", analysis.getProvider());
                analysisRef.put("providerVersion", analysis.getProviderVersion());
                analysisRef.put("status", analysis.getStatus());
                analysisRef.put("confidence", analysis.getConfidence());
                snapshot.put("analysis", analysisRef);
            }
            List<Map<String, Object>> candidates = new ArrayList<>();
            for (SimilarCandidate candidate : candidateMapper.selectList(Wrappers.<SimilarCandidate>lambdaQuery()
                    .eq(SimilarCandidate::getTaskId, task.getId()).orderByAsc(SimilarCandidate::getRankNo))) {
                Map<String, Object> value = new LinkedHashMap<>();
                value.put("id", candidate.getId());
                value.put("historyPartId", candidate.getHistoryPartId());
                value.put("rankNo", candidate.getRankNo());
                value.put("score", candidate.getScore());
                value.put("reason", candidate.getReasonSnapshot());
                value.put("selected", candidate.getSelected());
                candidates.add(value);
            }
            snapshot.put("candidates", candidates);
            List<Map<String, Object>> schemes = new ArrayList<>();
            for (QuoteScheme scheme : schemeMapper.selectList(Wrappers.<QuoteScheme>lambdaQuery()
                    .eq(QuoteScheme::getTaskId, task.getId()).orderByAsc(QuoteScheme::getCreatedAt))) {
                Map<String, Object> value = new LinkedHashMap<>();
                value.put("id", scheme.getId());
                value.put("schemeType", scheme.getSchemeType());
                value.put("sourcePartId", scheme.getSourcePartId());
                value.put("name", scheme.getName());
                value.put("status", scheme.getStatus());
                value.put("totalRunMinutes", scheme.getTotalRunMinutes());
                value.put("totalSetupMinutes", scheme.getTotalSetupMinutes());
                value.put("baseProcessAmount", scheme.getBaseProcessAmount());
                value.put("outsourcingAmount", scheme.getOutsourcingAmount());
                value.put("toolingAmount", scheme.getToolingAmount());
                value.put("inspectionAmount", scheme.getInspectionAmount());
                value.put("processingAmount", scheme.getProcessingAmount());
                value.put("materialAmount", scheme.getMaterialAmount());
                value.put("otherAmount", scheme.getOtherAmount());
                value.put("riskAmount", scheme.getRiskAmount());
                value.put("managementAmount", scheme.getManagementAmount());
                value.put("profitAmount", scheme.getProfitAmount());
                value.put("unitUntaxedAmount", scheme.getUnitUntaxedAmount());
                value.put("untaxedAmount", scheme.getUntaxedAmount());
                value.put("ruleVersion", scheme.getRuleVersion());
                value.put("materialPriceVersion", scheme.getMaterialPriceVersion());
                value.put("pricingSnapshot", scheme.getPricingSnapshotJson());
                value.put("steps", stepMapper.selectList(Wrappers.<QuoteStep>lambdaQuery()
                        .eq(QuoteStep::getSchemeId, scheme.getId()).orderByAsc(QuoteStep::getSeqNo)));
                schemes.add(value);
            }
            snapshot.put("schemes", schemes);
            return objectMapper.writeValueAsString(snapshot);
        } catch (Exception e) {
            throw new BizException("生成审核快照失败");
        }
    }

    private void validatePdf(QuoteTask task, SysFile file) {
        if (file == null) throw new BizException("文件不存在");
        if (!"pdf".equalsIgnoreCase(file.getExt())) throw new BizException("仅支持PDF图纸");
        if (file.getContentType() == null || file.getContentType().isBlank()
                || !"application/pdf".equalsIgnoreCase(file.getContentType())) {
            throw new BizException("文件MIME类型不是PDF");
        }
        if (file.getSize() == null || file.getSize() <= 0 || file.getSize() > MAX_PDF_SIZE) throw new BizException("PDF文件大小必须在50MB以内");
        if (!DRAWING_BIZ_TYPE.equals(file.getBizType()) || !Objects.equals(task.getId(), file.getBizId())) {
            throw new BizException("文件业务归属不匹配，请使用当前任务ID上传");
        }
        try (InputStream in = fileService.download(file.getId())) {
            byte[] header = in.readNBytes(5);
            if (header.length != 5 || !"%PDF-".equals(new String(header))) throw new BizException("文件头不是有效PDF");
        } catch (Exception e) {
            throw e instanceof BizException be ? be : new BizException("读取PDF失败");
        }
    }

    private QuoteTask editable(String id) {
        QuoteTask task = required(id);
        requireEditableReviewState(task);
        if (task.getAnalysisStatus() == QuoteAnalysisStatus.ANALYZING) {
            throw new BizException("分析中的任务只能查看或取消分析");
        }
        return task;
    }

    private void updateEditableTask(QuoteTask task, QuoteAnalysisStatus expectedAnalysisStatus) {
        var update = Wrappers.<QuoteTask>update()
                .eq("id", task.getId())
                .eq("analysis_status", expectedAnalysisStatus)
                .eq("review_status", task.getReviewStatus());
        if (taskMapper.update(task, update) != 1) {
            throw new BizException("任务状态已变化，请刷新后重试");
        }
    }

    private static void requireEditableReviewState(QuoteTask task) {
        if (task.getReviewStatus() == QuoteReviewStatus.FINALIZED || task.getReviewStatus() == QuoteReviewStatus.VOIDED
                || task.getReviewStatus() == QuoteReviewStatus.PENDING_REVIEW
                || task.getReviewStatus() == QuoteReviewStatus.APPROVED) {
            throw new BizException("当前审核状态不允许修改");
        }
    }

    private static void requireAnalyzed(QuoteTask task) {
        if (task.getAnalysisStatus() != QuoteAnalysisStatus.ANALYZED) {
            throw new BizException("请先完成图纸识别确认");
        }
    }

    private void requireProcessConfirmation(QuoteTask task, QuoteScheme scheme) {
        if (!Objects.equals(task.getSelectedSchemeId(), task.getProcessConfirmedSchemeId())
                || !Objects.equals(scheme.getId(), task.getProcessConfirmedSchemeId())
                || task.getProcessConfirmedBy() == null || task.getProcessConfirmedBy().isBlank()
                || task.getProcessConfirmedAt() == null
                || task.getProcessConfirmationSnapshotJson() == null
                || task.getProcessConfirmationSnapshotJson().isBlank()) {
            throw new BizException("所选方案尚未完成工艺确认");
        }
        if (!task.getProcessConfirmationSnapshotJson().equals(processConfirmationSnapshot(task, scheme))) {
            throw new BizException("工艺确认已失效，请重新确认");
        }
    }

    private String processConfirmationSnapshot(QuoteTask task, QuoteScheme scheme) {
        try {
            Map<String, Object> snapshot = new LinkedHashMap<>();
            snapshot.put("taskId", task.getId());
            snapshot.put("taskNo", task.getTaskNo());
            snapshot.put("drawingFileId", task.getDrawingFileId());
            snapshot.put("analysisGeneration", task.getAnalysisGeneration());
            snapshot.put("partNo", task.getPartNo());
            snapshot.put("drawingRevision", task.getDrawingRevision());
            snapshot.put("partName", task.getPartName());
            snapshot.put("category", task.getCategory());
            snapshot.put("materialCode", task.getMaterialCode());
            snapshot.put("materialName", task.getMaterialName());
            snapshot.put("dimensions", task.getDimensions());
            snapshot.put("toleranceRequirements", task.getToleranceRequirements());
            snapshot.put("surfaceRoughness", task.getSurfaceRoughness());
            snapshot.put("surfaceTreatment", task.getSurfaceTreatment());
            snapshot.put("structureFeatures", task.getStructureFeatures());
            snapshot.put("technicalRequirements", task.getTechnicalRequirements());
            snapshot.put("quantity", task.getQuantity());
            SimilarCandidate selectedCandidate = candidateMapper.selectOne(
                    Wrappers.<SimilarCandidate>lambdaQuery()
                            .eq(SimilarCandidate::getTaskId, task.getId())
                            .eq(SimilarCandidate::getSelected, true)
                            .orderByAsc(SimilarCandidate::getRankNo)
                            .last("LIMIT 1"));
            if (selectedCandidate != null) {
                Map<String, Object> candidate = new LinkedHashMap<>();
                candidate.put("candidateId", selectedCandidate.getId());
                candidate.put("historyPartId", selectedCandidate.getHistoryPartId());
                candidate.put("rankNo", selectedCandidate.getRankNo());
                candidate.put("reason", selectedCandidate.getReasonSnapshot());
                snapshot.put("selectedCandidate", candidate);
            }
            Map<String, Object> schemeSnapshot = new LinkedHashMap<>();
            schemeSnapshot.put("schemeId", scheme.getId());
            schemeSnapshot.put("schemeType", scheme.getSchemeType());
            schemeSnapshot.put("sourcePartId", scheme.getSourcePartId());
            schemeSnapshot.put("name", scheme.getName());
            snapshot.put("scheme", schemeSnapshot);
            List<Map<String, Object>> steps = new ArrayList<>();
            for (QuoteStep step : stepMapper.selectList(Wrappers.<QuoteStep>lambdaQuery()
                    .eq(QuoteStep::getSchemeId, scheme.getId()).orderByAsc(QuoteStep::getSeqNo))) {
                Map<String, Object> value = new LinkedHashMap<>();
                value.put("id", step.getId());
                value.put("seqNo", step.getSeqNo());
                value.put("processId", step.getProcessId());
                value.put("processName", step.getProcessName());
                value.put("machineClass", step.getMachineClass());
                value.put("equipmentCode", step.getEquipmentCode());
                value.put("runMinutes", step.getRunMinutes());
                value.put("setupMinutes", step.getSetupMinutes());
                value.put("materialCoefficient", step.getMaterialCoefficient());
                value.put("difficultyCoefficient", step.getDifficultyCoefficient());
                value.put("adjustmentCoefficient", step.getAdjustmentCoefficient());
                value.put("changeRuleCode", step.getChangeRuleCode());
                value.put("sourceType", step.getSourceType());
                value.put("sourceRefId", step.getSourceRefId());
                value.put("changeReason", step.getChangeReason());
                value.put("confidence", step.getConfidence());
                steps.add(value);
            }
            snapshot.put("steps", steps);
            return objectMapper.writeValueAsString(snapshot);
        } catch (Exception e) {
            throw new BizException("生成工艺确认快照失败");
        }
    }

    private void requireStepsConfirmed(String schemeId) {
        long unconfirmed = stepMapper.selectCount(Wrappers.<QuoteStep>lambdaQuery()
                .eq(QuoteStep::getSchemeId, schemeId)
                .eq(QuoteStep::getSourceType, "REVIEW_REQUIRED"));
        if (unconfirmed > 0) {
            throw new BizException("方案存在待工艺员确认的差异工序，请逐项确认后再报价");
        }
    }

    public QuoteTask required(String id) {
        QuoteTask task = getById(id);
        if (task == null) throw new BizException("测算任务不存在");
        return task;
    }

    private QuoteScheme requiredScheme(String id) {
        QuoteScheme scheme = schemeMapper.selectById(id);
        if (scheme == null) throw new BizException("报价方案不存在");
        return scheme;
    }

    private static void resetCalculatedAmounts(QuoteScheme scheme) {
        scheme.setStatus("DRAFT");
        scheme.setTotalRunMinutes(BigDecimal.ZERO);
        scheme.setTotalSetupMinutes(BigDecimal.ZERO);
        scheme.setBaseProcessAmount(BigDecimal.ZERO);
        scheme.setProcessingAmount(BigDecimal.ZERO);
        scheme.setMaterialAmount(BigDecimal.ZERO);
        scheme.setRiskAmount(BigDecimal.ZERO);
        scheme.setManagementAmount(BigDecimal.ZERO);
        scheme.setProfitAmount(BigDecimal.ZERO);
        scheme.setUnitUntaxedAmount(BigDecimal.ZERO);
        scheme.setUntaxedAmount(BigDecimal.ZERO);
        scheme.setRuleVersion(null);
        scheme.setMaterialPriceVersion(null);
        scheme.setPricingSnapshotJson(null);
        scheme.setSnapshotJson(null);
    }

    private static void clearProcessConfirmation(QuoteTask task) {
        task.setProcessConfirmedSchemeId(null);
        task.setProcessConfirmedBy(null);
        task.setProcessConfirmedAt(null);
        task.setProcessConfirmationSnapshotJson(null);
    }

    private static BigDecimal nonNegative(BigDecimal value, String name) {
        if (value == null) return BigDecimal.ZERO;
        if (value.signum() < 0) throw new BizException(name + "不能小于0");
        return value;
    }

    private static void requireChangeReason(String value) {
        if (value == null || value.isBlank()) throw new BizException("新增或修改工序必须填写调整原因");
    }

    private static boolean sameStepInput(QuoteStep existing, QuoteStep replacement) {
        return sameText(existing.getProcessId(), replacement.getProcessId())
                && sameText(existing.getProcessName(), replacement.getProcessName())
                && sameText(existing.getMachineClass(), replacement.getMachineClass())
                && sameText(existing.getEquipmentCode(), replacement.getEquipmentCode())
                && sameDecimal(zero(existing.getRunMinutes()), replacement.getRunMinutes())
                && sameDecimal(zero(existing.getSetupMinutes()), replacement.getSetupMinutes())
                && sameDecimal(existing.getMaterialCoefficient() == null
                        ? BigDecimal.ONE : existing.getMaterialCoefficient(), replacement.getMaterialCoefficient())
                && sameDecimal(existing.getDifficultyCoefficient() == null
                        ? BigDecimal.ONE : existing.getDifficultyCoefficient(), replacement.getDifficultyCoefficient())
                && sameDecimal(existing.getAdjustmentCoefficient() == null
                        ? BigDecimal.ONE : existing.getAdjustmentCoefficient(), replacement.getAdjustmentCoefficient())
                && sameText(existing.getChangeRuleCode(), replacement.getChangeRuleCode())
                && sameText(existing.getChangeReason(), replacement.getChangeReason());
    }

    private static boolean sameDecimal(BigDecimal left, BigDecimal right) {
        return left == null ? right == null : right != null && left.compareTo(right) == 0;
    }

    private static boolean sameText(String left, String right) {
        if (left == null || left.isBlank()) return right == null || right.isBlank();
        return right != null && left.equals(right);
    }

    private static BigDecimal zero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private static BigDecimal positiveDefault(BigDecimal value, BigDecimal defaultValue, String name) {
        if (value == null) return defaultValue;
        if (value.signum() <= 0) throw new BizException(name + "必须大于0");
        return value;
    }

    private static String blankDefault(String value, String defaultValue) {
        return value == null || value.isBlank() ? defaultValue : value;
    }

    private static String normalizeQuoteType(String value, String defaultValue) {
        String normalized = blankDefault(value, defaultValue);
        if (!PROCESSING_ONLY.equals(normalized) && !PROCESSING_WITH_MATERIAL.equals(normalized)) {
            throw new BizException("报价类型无效");
        }
        return normalized;
    }

    private static String nextTaskNo() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase();
        return "EST" + LocalDateTime.now().format(TASK_NO_FMT) + suffix;
    }

    private static String csv(Object value) {
        if (value == null) return "";
        String text = value.toString().replace("\"", "\"\"");
        if (!text.isEmpty() && "=+-@\t\r".indexOf(text.charAt(0)) >= 0) text = "'" + text;
        return text.contains(",") || text.contains("\"") || text.contains("\n") ? "\"" + text + "\"" : text;
    }

    private static boolean causedByConstraint(Throwable exception, String constraintName) {
        for (Throwable current = exception; current != null; current = current.getCause()) {
            if (current.getMessage() != null && current.getMessage().contains(constraintName)) return true;
        }
        return false;
    }

    private static BigDecimal nvl(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
