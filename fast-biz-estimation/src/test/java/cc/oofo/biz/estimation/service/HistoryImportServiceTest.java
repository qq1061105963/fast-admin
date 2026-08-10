package cc.oofo.biz.estimation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.never;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.ExcelWriter;

import cc.oofo.biz.estimation.dto.HistoryImportReport;
import cc.oofo.biz.estimation.entity.HistoryPart;
import cc.oofo.biz.estimation.entity.HistoryStep;
import cc.oofo.biz.estimation.mapper.HistoryPartMapper;
import cc.oofo.biz.estimation.mapper.HistoryStepMapper;
import cc.oofo.framework.exception.BizException;
import cc.oofo.system.file.entity.SysFile;
import cc.oofo.system.file.service.SysFileService;

@ExtendWith(MockitoExtension.class)
class HistoryImportServiceTest {
    @Mock private SysFileService fileService;
    @Mock private HistoryPartMapper historyPartMapper;
    @Mock private HistoryStepMapper historyStepMapper;
    @Mock private EstimationFileCleanupService fileCleanupService;

    private HistoryImportService service;

    @BeforeEach
    void setUp() {
        service = new HistoryImportService(fileService, historyPartMapper, historyStepMapper,
                fileCleanupService);
    }

    @Test
    void importsActualHistoryHeadersAndGroupsStepsByPartNumber() {
        byte[] workbook = workbook();
        SysFile file = new SysFile();
        file.setBizType(HistoryImportService.IMPORT_BIZ_TYPE);
        file.setExt("xlsx");
        file.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        file.setSize((long) workbook.length);
        when(fileService.getById("file-1")).thenReturn(file);
        when(fileService.download("file-1")).thenReturn(new ByteArrayInputStream(workbook));
        when(historyPartMapper.selectList(null)).thenReturn(List.of());

        HistoryImportReport report = service.importFile("file-1");

        assertThat(report.getTotalRows()).isEqualTo(2);
        assertThat(report.getPartCount()).isEqualTo(1);
        assertThat(report.getStepCount()).isEqualTo(2);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<HistoryPart>> partCaptor = ArgumentCaptor.forClass(List.class);
        verify(historyPartMapper).batchUpsert(partCaptor.capture());
        assertThat(partCaptor.getValue()).hasSize(1);
        HistoryPart savedPart = partCaptor.getValue().getFirst();
        assertThat(savedPart.getId()).isNotBlank();
        assertThat(savedPart.getPartNo()).isEqualTo("X20025551");
        assertThat(savedPart.getDrawingRevision()).isEqualTo("B");
        assertThat(savedPart.getHistoricalPrice()).isEqualByComparingTo("155.04");
        assertThat(savedPart.getSourceFileId()).isEqualTo("file-1");
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<HistoryStep>> stepCaptor = ArgumentCaptor.forClass(List.class);
        verify(historyStepMapper).batchInsert(stepCaptor.capture());
        assertThat(stepCaptor.getValue()).extracting(HistoryStep::getProcessName)
                .containsExactly("5数铣", "10钳工");
        assertThat(stepCaptor.getValue()).extracting(HistoryStep::getHistoryPartId)
                .containsOnly(savedPart.getId());
        verify(historyStepMapper).deletePreviousVersionsByHistoryPartIds(List.of(savedPart.getId()));
        verify(historyStepMapper).softDeleteActiveByHistoryPartIds(
                org.mockito.ArgumentMatchers.eq(List.of(savedPart.getId())), any(), any(), any());
    }

    @Test
    void rejectsWorkbookUploadedForAnotherBusiness() {
        SysFile file = new SysFile();
        file.setBizType("other_business");
        file.setExt("xlsx");
        file.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        file.setSize(1024L);
        when(fileService.getById("file-1")).thenReturn(file);

        assertThatThrownBy(() -> service.importFile("file-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("文件业务类型不是历史工时导入");
    }

    @Test
    void rejectsWorkbookWithMismatchedMimeType() {
        SysFile file = new SysFile();
        file.setBizType(HistoryImportService.IMPORT_BIZ_TYPE);
        file.setExt("xlsx");
        file.setContentType("application/octet-stream");
        file.setSize(1024L);
        when(fileService.getById("file-1")).thenReturn(file);

        assertThatThrownBy(() -> service.importFile("file-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("文件MIME类型不是XLSX");
        verify(fileService, never()).download("file-1");
    }

    @Test
    void rejectsWorkbookWithInvalidZipHeader() {
        SysFile file = new SysFile();
        file.setBizType(HistoryImportService.IMPORT_BIZ_TYPE);
        file.setExt("xlsx");
        file.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        file.setSize(8L);
        when(fileService.getById("file-1")).thenReturn(file);
        when(fileService.download("file-1")).thenReturn(new ByteArrayInputStream(new byte[8]));

        assertThatThrownBy(() -> service.importFile("file-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("文件头不是有效XLSX");
        org.mockito.Mockito.verifyNoInteractions(historyPartMapper, historyStepMapper);
    }

    @Test
    void rejectsNegativeTimeBeforePersistingImportedHistory() {
        byte[] workbook = workbookWithNegativeTime();
        SysFile file = new SysFile();
        file.setBizType(HistoryImportService.IMPORT_BIZ_TYPE);
        file.setExt("xlsx");
        file.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        file.setSize((long) workbook.length);
        when(fileService.getById("file-1")).thenReturn(file);
        when(fileService.download("file-1")).thenReturn(new ByteArrayInputStream(workbook));

        assertThatThrownBy(() -> service.importFile("file-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("工序工时 第2行运行工时不能小于0");
        org.mockito.Mockito.verifyNoInteractions(historyPartMapper, historyStepMapper);
    }

    @Test
    void keepsDifferentDrawingRevisionsAsSeparateHistoryParts() {
        byte[] workbook = workbookWithTwoRevisions();
        SysFile file = new SysFile();
        file.setBizType(HistoryImportService.IMPORT_BIZ_TYPE);
        file.setExt("xlsx");
        file.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        file.setSize((long) workbook.length);
        when(fileService.getById("file-1")).thenReturn(file);
        when(fileService.download("file-1")).thenReturn(new ByteArrayInputStream(workbook));
        when(historyPartMapper.selectList(null)).thenReturn(List.of());

        HistoryImportReport report = service.importFile("file-1");

        assertThat(report.getPartCount()).isEqualTo(2);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<HistoryPart>> partCaptor = ArgumentCaptor.forClass(List.class);
        verify(historyPartMapper).batchUpsert(partCaptor.capture());
        assertThat(partCaptor.getValue()).extracting(HistoryPart::getDrawingRevision)
                .containsExactlyInAnyOrder("B", "C");
    }

    @Test
    void rejectsSamePartRevisionAcrossMultipleProcessSheetsBeforePersisting() {
        byte[] workbook = workbookWithDuplicateProcessSheets();
        SysFile file = new SysFile();
        file.setBizType(HistoryImportService.IMPORT_BIZ_TYPE);
        file.setExt("xlsx");
        file.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        file.setSize((long) workbook.length);
        when(fileService.getById("file-1")).thenReturn(file);
        when(fileService.download("file-1")).thenReturn(new ByteArrayInputStream(workbook));

        assertThatThrownBy(() -> service.importFile("file-1"))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("P-001")
                .hasMessageContaining("版次 B")
                .hasMessageContaining("工序路线一")
                .hasMessageContaining("工序路线二");
        org.mockito.Mockito.verifyNoInteractions(historyPartMapper, historyStepMapper);
    }

    @Test
    void mergesPriceSheetAndProcessSheetForSamePartRevision() {
        byte[] workbook = workbookWithPriceAndProcessSheets();
        SysFile file = new SysFile();
        file.setBizType(HistoryImportService.IMPORT_BIZ_TYPE);
        file.setExt("xlsx");
        file.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        file.setSize((long) workbook.length);
        when(fileService.getById("file-1")).thenReturn(file);
        when(fileService.download("file-1")).thenReturn(new ByteArrayInputStream(workbook));
        when(historyPartMapper.selectList(null)).thenReturn(List.of());

        HistoryImportReport report = service.importFile("file-1");

        assertThat(report.getPartCount()).isEqualTo(1);
        assertThat(report.getStepCount()).isEqualTo(1);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<HistoryPart>> partCaptor = ArgumentCaptor.forClass(List.class);
        verify(historyPartMapper).batchUpsert(partCaptor.capture());
        assertThat(partCaptor.getValue()).singleElement().satisfies(part -> {
            assertThat(part.getPartNo()).isEqualTo("P-001");
            assertThat(part.getDrawingRevision()).isEqualTo("B");
            assertThat(part.getHistoricalPrice()).isEqualByComparingTo("120");
        });
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<HistoryStep>> stepCaptor = ArgumentCaptor.forClass(List.class);
        verify(historyStepMapper).batchInsert(stepCaptor.capture());
        assertThat(stepCaptor.getValue()).singleElement()
                .extracting(HistoryStep::getProcessName).isEqualTo("数控铣");
    }

    @Test
    void persistsLargePartImportsInBoundedBatches() {
        byte[] workbook = workbookWithPartCount(501);
        SysFile file = new SysFile();
        file.setBizType(HistoryImportService.IMPORT_BIZ_TYPE);
        file.setExt("xlsx");
        file.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        file.setSize((long) workbook.length);
        when(fileService.getById("file-1")).thenReturn(file);
        when(fileService.download("file-1")).thenReturn(new ByteArrayInputStream(workbook));
        when(historyPartMapper.selectList(null)).thenReturn(List.of());

        HistoryImportReport report = service.importFile("file-1");

        assertThat(report.getPartCount()).isEqualTo(501);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<HistoryPart>> captor = ArgumentCaptor.forClass(List.class);
        verify(historyPartMapper, org.mockito.Mockito.times(2)).batchUpsert(captor.capture());
        assertThat(captor.getAllValues()).extracting(List::size).containsExactly(500, 1);
    }

    @Test
    void removesThePreviousImportFileAfterItsLastSourceReferenceIsReplaced() {
        byte[] workbook = workbook();
        SysFile currentFile = new SysFile();
        currentFile.setBizType(HistoryImportService.IMPORT_BIZ_TYPE);
        currentFile.setExt("xlsx");
        currentFile.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        currentFile.setSize((long) workbook.length);
        SysFile previousFile = new SysFile();
        previousFile.setId("old-file");
        previousFile.setBizType(HistoryImportService.IMPORT_BIZ_TYPE);
        HistoryPart existing = new HistoryPart();
        existing.setId("part-1");
        existing.setPartNo("X20025551");
        existing.setDrawingRevision("B");
        existing.setSourceFileId("old-file");
        when(fileService.getById("file-1")).thenReturn(currentFile);
        when(fileService.getById("old-file")).thenReturn(previousFile);
        when(fileService.download("file-1")).thenReturn(new ByteArrayInputStream(workbook));
        when(historyPartMapper.selectList(null)).thenReturn(List.of(existing));
        when(historyPartMapper.selectCount(any())).thenReturn(0L);

        service.importFile("file-1");

        verify(fileCleanupService).deleteInNewTransaction("old-file");
    }

    @Test
    void keepsThePreviousImportFileWhileAnotherHistoryPartStillReferencesIt() {
        byte[] workbook = workbook();
        SysFile currentFile = new SysFile();
        currentFile.setBizType(HistoryImportService.IMPORT_BIZ_TYPE);
        currentFile.setExt("xlsx");
        currentFile.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        currentFile.setSize((long) workbook.length);
        HistoryPart existing = new HistoryPart();
        existing.setId("part-1");
        existing.setPartNo("X20025551");
        existing.setDrawingRevision("B");
        existing.setSourceFileId("old-file");
        when(fileService.getById("file-1")).thenReturn(currentFile);
        when(fileService.download("file-1")).thenReturn(new ByteArrayInputStream(workbook));
        when(historyPartMapper.selectList(null)).thenReturn(List.of(existing));
        when(historyPartMapper.selectCount(any())).thenReturn(1L);

        service.importFile("file-1");

        verify(fileCleanupService, never()).deleteInNewTransaction("old-file");
    }

    @Test
    void deletesOnlyHistoryImportBusinessFile() {
        SysFile file = new SysFile();
        file.setBizType(HistoryImportService.IMPORT_BIZ_TYPE);
        when(fileService.getById("file-1")).thenReturn(file);

        service.deleteImportFile("file-1");

        verify(fileCleanupService).deleteAfterCommit("file-1");
    }

    @Test
    void refusesToDeleteSuccessfulHistoryImportSourceFile() {
        SysFile file = new SysFile();
        file.setBizType(HistoryImportService.IMPORT_BIZ_TYPE);
        when(fileService.getById("file-1")).thenReturn(file);
        when(historyPartMapper.selectCount(any())).thenReturn(1L);

        assertThatThrownBy(() -> service.deleteImportFile("file-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("历史导入文件已被导入结果引用，不能删除");

        verify(fileCleanupService, never()).deleteAfterCommit("file-1");
    }

    private static byte[] workbook() {
        List<List<String>> head = List.of(
                List.of("料号"), List.of("图纸版本"), List.of("零件名称"), List.of("材料"), List.of("工序"),
                List.of("加工分类"), List.of("运行工时（min）"), List.of("准结工时（min）"),
                List.of("未税单价"), List.of("工序"), List.of("未税合计"), List.of("价格来源"));
        List<List<Object>> rows = List.of(
                List.of("X20025551", "B", "封条", "3A21", "5数铣", "三轴", 65.83, 98.33,
                        82.77, "5数铣10钳工", 155.04, "XHJTSJB-1"),
                List.of("X20025551", "B", "封条", "3A21", "10钳工", "钳工", 12.17, 10,
                        7.21, "", "", "XHJTSJB-1"));
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        EasyExcel.write(output).head(head).sheet("工序工时").doWrite(rows);
        return output.toByteArray();
    }

    private static byte[] workbookWithNegativeTime() {
        List<List<String>> head = List.of(List.of("料号"), List.of("工序名称"), List.of("运行工时（min）"));
        List<List<Object>> rows = List.of(List.of("X20025551", "5数铣", -1));
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        EasyExcel.write(output).head(head).sheet("工序工时").doWrite(rows);
        return output.toByteArray();
    }

    private static byte[] workbookWithTwoRevisions() {
        List<List<String>> head = List.of(List.of("料号"), List.of("图纸版本"), List.of("未税合计"));
        List<List<Object>> rows = List.of(
                List.of("X20025551", "B", 100),
                List.of("X20025551", "C", 120));
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        EasyExcel.write(output).head(head).sheet("历史价格").doWrite(rows);
        return output.toByteArray();
    }

    private static byte[] workbookWithDuplicateProcessSheets() {
        List<List<String>> head = List.of(
                List.of("料号"), List.of("图纸版本"), List.of("工序名称"), List.of("运行工时（min）"));
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ExcelWriter writer = EasyExcel.write(output).build();
        writer.write(List.of(List.of("P-001", "B", "数控铣", 10)),
                EasyExcel.writerSheet("工序路线一").head(head).build());
        writer.write(List.of(List.of("P-001", "B", "钳工", 5)),
                EasyExcel.writerSheet("工序路线二").head(head).build());
        writer.finish();
        return output.toByteArray();
    }

    private static byte[] workbookWithPriceAndProcessSheets() {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ExcelWriter writer = EasyExcel.write(output).build();
        writer.write(List.of(List.of("P-001", "B", 120)), EasyExcel.writerSheet("历史价格")
                .head(List.of(List.of("料号"), List.of("图纸版本"), List.of("未税合计"))).build());
        writer.write(List.of(List.of("P-001", "B", "数控铣", 10)), EasyExcel.writerSheet("工序工时")
                .head(List.of(List.of("料号"), List.of("图纸版本"), List.of("工序名称"),
                        List.of("运行工时（min）"))).build());
        writer.finish();
        return output.toByteArray();
    }

    private static byte[] workbookWithPartCount(int count) {
        List<List<String>> head = List.of(List.of("料号"), List.of("未税合计"));
        List<List<Object>> rows = new java.util.ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            rows.add(List.of("PART-" + index, index + 1));
        }
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        EasyExcel.write(output).head(head).sheet("历史价格").doWrite(rows);
        return output.toByteArray();
    }
}
