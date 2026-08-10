package cc.oofo.biz.estimation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.baomidou.mybatisplus.core.conditions.Wrapper;

import cc.oofo.biz.estimation.dto.AttachDrawingDto;
import cc.oofo.biz.estimation.dto.FeatureUpdateDto;
import cc.oofo.biz.estimation.dto.QuoteCreateDto;
import cc.oofo.biz.estimation.dto.QuoteDetailDto;
import cc.oofo.biz.estimation.dto.QuoteStepDto;
import cc.oofo.biz.estimation.dto.QuoteStepsSaveDto;
import cc.oofo.biz.estimation.dto.QuoteUpdateDto;
import cc.oofo.biz.estimation.dto.ReviewDto;
import cc.oofo.biz.estimation.dto.SchemeCostsDto;
import cc.oofo.biz.estimation.dto.TimeFeedbackDetailDto;
import cc.oofo.biz.estimation.entity.HistoryPart;
import cc.oofo.biz.estimation.entity.HistoryStep;
import cc.oofo.biz.estimation.entity.AnalysisSnapshot;
import cc.oofo.biz.estimation.entity.DrawingPreview;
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
import cc.oofo.framework.exception.BizException;
import cc.oofo.system.file.entity.SysFile;
import cc.oofo.system.file.service.SysFileService;

@ExtendWith(MockitoExtension.class)
class QuoteServiceTest {
    @Mock private SysFileService fileService;
    @Mock private QuoteTaskMapper taskMapper;
    @Mock private QuoteSchemeMapper schemeMapper;
    @Mock private QuoteStepMapper stepMapper;
    @Mock private AnalysisSnapshotMapper snapshotMapper;
    @Mock private SimilarCandidateMapper candidateMapper;
    @Mock private ReviewLogMapper reviewLogMapper;
    @Mock private HistoryPartMapper historyPartMapper;
    @Mock private HistoryStepMapper historyStepMapper;
    @Mock private PricingService pricingService;
    @Mock private QuoteAnalysisService analysisService;
    @Mock private EstimationFileReferenceChecker fileReferenceChecker;
    @Mock private EstimationFileCleanupService fileCleanupService;
    @Mock private DrawingPreviewService previewService;
    @Mock private TimeFeedbackService timeFeedbackService;
    private QuoteService service;

    @BeforeEach
    void setUp() {
        service = spy(new QuoteService(fileService, taskMapper, schemeMapper, stepMapper, snapshotMapper,
                candidateMapper, reviewLogMapper, historyPartMapper, historyStepMapper,
                pricingService, analysisService, fileReferenceChecker, fileCleanupService, previewService,
                timeFeedbackService, new ObjectMapper()));
        org.mockito.Mockito.lenient().when(taskMapper.update(any(), any())).thenReturn(1);
    }

    @Test
    void detailIncludesSafeActualTimeFeedbackProjection() throws Exception {
        QuoteTask task = editableTask();
        TimeFeedbackDetailDto feedback = TimeFeedbackDetailDto.builder()
                .items(List.of(TimeFeedbackDetailDto.Item.builder()
                        .stepId("step-1")
                        .processName("数控铣")
                        .actualRunTotalMinutes(new BigDecimal("120"))
                        .build()))
                .summary(TimeFeedbackDetailDto.Summary.builder()
                        .stepCount(1)
                        .feedbackCount(1)
                        .coverageRate(BigDecimal.ONE)
                        .build())
                .build();
        doReturn(task).when(service).required("task-1");
        when(timeFeedbackService.detail("task-1")).thenReturn(feedback);

        var detail = service.detail("task-1");
        String responseJson = new ObjectMapper().writeValueAsString(detail);

        assertThat(detail.getTimeFeedback()).isSameAs(feedback);
        assertThat(responseJson).contains("actualRunTotalMinutes", "step-1");
        assertThat(responseJson).doesNotContain("snapshot", "normalizedResult", "rawResult");
    }

    @Test
    void detailDoesNotExposeInternalDrawingFileId() throws Exception {
        QuoteTask task = editableTask();
        task.setDrawingFileId("secret-drawing-file-id");
        SysFile file = new SysFile();
        file.setId("secret-drawing-file-id");
        file.setOriginalName("drawing.pdf");
        file.setContentType("application/pdf");
        file.setExt("pdf");
        file.setHash("safe-file-hash");
        doReturn(task).when(service).required("task-1");
        when(fileService.getById("secret-drawing-file-id")).thenReturn(file);

        String responseJson = new ObjectMapper().writeValueAsString(service.detail("task-1"));

        assertThat(responseJson).contains("\"hasDrawing\":true", "safe-file-hash");
        assertThat(responseJson).doesNotContain("secret-drawing-file-id", "drawingFileId");
    }

    @Test
    void rejectsBlankPartNumberBeforeConfirmingAnalysis() {
        FeatureUpdateDto dto = new FeatureUpdateDto();
        dto.setPartNo("  ");

        assertThatThrownBy(() -> service.updateFeatures("task-1", dto, "operator-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("零件号不能为空");
    }

    @Test
    void manualFeatureConfirmationWritesAuditTimelineEntry() {
        QuoteTask task = editableTask();
        FeatureUpdateDto dto = new FeatureUpdateDto();
        dto.setPartNo(" P-001 ");
        dto.setSurfaceTreatment("阳极氧化");
        doReturn(task).when(service).required("task-1");
        ArgumentCaptor<ReviewLog> captor = ArgumentCaptor.forClass(ReviewLog.class);

        service.updateFeatures("task-1", dto, "operator-1");

        assertThat(task.getPartNo()).isEqualTo("P-001");
        assertThat(task.getSurfaceTreatment()).isEqualTo("阳极氧化");
        verify(reviewLogMapper).insert(captor.capture());
        assertThat(captor.getValue().getAction()).isEqualTo("FEATURE_CONFIRM");
        assertThat(captor.getValue().getOperatorId()).isEqualTo("operator-1");
    }

    @Test
    void detailReturnsSafeDrawingMetadataWithoutStorageLocation() {
        QuoteTask task = editableTask();
        task.setDrawingFileId("file-1");
        SysFile file = new SysFile();
        file.setId("file-1");
        file.setOriginalName("零件图.pdf");
        file.setSize(2048L);
        file.setContentType("application/pdf");
        file.setExt("pdf");
        file.setHash("abc123");
        file.setStorageKey("private/storage/key.pdf");
        file.setUrl("https://storage.example/private.pdf");
        doReturn(task).when(service).required("task-1");
        when(fileService.getById("file-1")).thenReturn(file);

        var detail = service.detail("task-1");

        assertThat(detail.getDrawingFile().getOriginalName()).isEqualTo("零件图.pdf");
        assertThat(detail.getDrawingFile().getSize()).isEqualTo(2048L);
        assertThat(detail.getDrawingFile().getHash()).isEqualTo("abc123");
        assertThat(detail.getDrawingFile()).hasNoNullFieldsOrPropertiesExcept();
    }

    @Test
    void detailExposesCandidateDrawingAvailabilityWithoutInternalFileIds() throws Exception {
        QuoteTask task = editableTask();
        SimilarCandidate candidate = new SimilarCandidate();
        candidate.setId("candidate-1");
        candidate.setTaskId("task-1");
        candidate.setHistoryPartId("history-1");
        HistoryPart history = new HistoryPart();
        history.setId("history-1");
        history.setPartNo("P-001");
        history.setDrawingFileId("secret-history-drawing-id");
        history.setSourceFileId("secret-import-file-id");
        SysFile drawing = new SysFile();
        drawing.setId("secret-history-drawing-id");
        doReturn(task).when(service).required("task-1");
        when(candidateMapper.selectList(any())).thenReturn(List.of(candidate));
        when(historyPartMapper.selectById("history-1")).thenReturn(history);
        when(fileService.getById("secret-history-drawing-id")).thenReturn(drawing);

        var detail = service.detail("task-1");
        String responseJson = new ObjectMapper().writeValueAsString(detail);

        assertThat(detail.getCandidates()).singleElement().satisfies(value -> {
            assertThat(value.getHistoryPart().getPartNo()).isEqualTo("P-001");
            assertThat(value.getHistoryPart().getHasDrawing()).isTrue();
        });
        var historyPartJson = new ObjectMapper().readTree(responseJson)
                .path("candidates").get(0).path("historyPart");
        assertThat(historyPartJson.has("drawingFileId")).isFalse();
        assertThat(historyPartJson.has("sourceFileId")).isFalse();
        assertThat(responseJson).doesNotContain("secret-history-drawing-id", "secret-import-file-id");
    }

    @Test
    void historySearchUsesSafeProjectionWithoutInternalFileReferences() throws Exception {
        HistoryPart history = new HistoryPart();
        history.setId("history-1");
        history.setPartNo("P-001");
        history.setDrawingRevision("B");
        history.setPartName("试件");
        history.setDrawingFileId("secret-history-drawing-id");
        history.setSourceFileId("secret-import-file-id");
        history.setSourceTaskId("secret-source-task-id");
        when(historyPartMapper.selectList(any())).thenReturn(List.of(history));

        var result = service.searchHistory("P-001");
        String responseJson = new ObjectMapper().writeValueAsString(result);

        assertThat(result).singleElement().satisfies(value -> {
            assertThat(value.getId()).isEqualTo("history-1");
            assertThat(value.getPartNo()).isEqualTo("P-001");
            assertThat(value.getDrawingRevision()).isEqualTo("B");
        });
        assertThat(responseJson).doesNotContain(
                "drawingFileId", "sourceFileId", "sourceTaskId",
                "secret-history-drawing-id", "secret-import-file-id", "secret-source-task-id");
    }

    @Test
    void candidateDrawingRequiresCandidateOwnershipAndLinkedHistoryFile() {
        QuoteTask task = editableTask();
        SimilarCandidate candidate = new SimilarCandidate();
        candidate.setId("candidate-1");
        candidate.setTaskId("task-1");
        candidate.setHistoryPartId("history-1");
        HistoryPart history = new HistoryPart();
        history.setId("history-1");
        history.setDrawingFileId("history-drawing-1");
        SysFile file = new SysFile();
        file.setId("history-drawing-1");
        doReturn(task).when(service).required("task-1");
        when(candidateMapper.selectById("candidate-1")).thenReturn(candidate);
        when(historyPartMapper.selectById("history-1")).thenReturn(history);
        when(fileService.getById("history-drawing-1")).thenReturn(file);

        assertThat(service.candidateDrawingFile("task-1", "candidate-1")).isSameAs(file);

        candidate.setTaskId("another-task");
        assertThatThrownBy(() -> service.candidateDrawingFile("task-1", "candidate-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("历史候选不属于当前任务");
    }

    @Test
    void detailDoesNotExposeRawAnalysisText() throws Exception {
        QuoteTask task = editableTask();
        AnalysisSnapshot snapshot = new AnalysisSnapshot();
        snapshot.setId("snapshot-1");
        snapshot.setProvider("PDF_TEXT");
        snapshot.setProviderVersion("1");
        snapshot.setStatus("SUCCESS");
        snapshot.setConfidence(new BigDecimal("0.8"));
        snapshot.setRawResult("机密图纸全文");
        snapshot.setNormalizedResult("{\"extractedText\":\"机密图纸全文\"," 
                + "\"fieldConfidences\":{\"partNo\":0.9},"
                + "\"fieldSources\":{\"partNo\":\"PDF_TEXT\"},"
                + "\"ocrPages\":[{\"pageNumber\":1,\"text\":\"OCR机密全文\"}]}");
        doReturn(task).when(service).required("task-1");
        when(snapshotMapper.selectOne(any())).thenReturn(snapshot);

        var detail = service.detail("task-1");
        String responseJson = new ObjectMapper().writeValueAsString(detail);

        assertThat(detail.getLatestAnalysis().getFieldConfidences().get("partNo"))
                .isEqualByComparingTo("0.9");
        assertThat(detail.getLatestAnalysis().getFieldSources().get("partNo")).isEqualTo("PDF_TEXT");
        assertThat(responseJson).doesNotContain("机密图纸全文", "OCR机密全文", "rawResult",
                "normalizedResult", "extractedText", "ocrPages");
    }

    @Test
    void detailDoesNotExposeInternalReviewSnapshots() throws Exception {
        QuoteTask task = editableTask();
        ReviewLog log = new ReviewLog();
        log.setId("log-1");
        log.setTaskId("task-1");
        log.setAction("FEATURE_CONFIRM");
        log.setOperatorId("operator-1");
        log.setSnapshot("{\"analysisGeneration\":7,\"drawingFileId\":\"secret-file-id\",\"internal\":true}");
        doReturn(task).when(service).required("task-1");
        when(reviewLogMapper.selectList(any())).thenReturn(List.of(log));

        QuoteDetailDto detail = service.detail("task-1");
        String responseJson = new ObjectMapper().writeValueAsString(detail);

        assertThat(responseJson).contains("FEATURE_CONFIRM", "operator-1");
        assertThat(detail.getReviewLogs().getFirst().getAnalysisGeneration()).isEqualTo(7);
        assertThat(responseJson).doesNotContain(
                "snapshot", "taskId", "secret-file-id", "internal");
    }

    @Test
    void detailDoesNotExposeInternalSchemeSnapshots() throws Exception {
        QuoteTask task = editableTask();
        QuoteScheme scheme = new QuoteScheme();
        scheme.setId("scheme-1");
        scheme.setTaskId("task-1");
        scheme.setName("历史复用");
        scheme.setSchemeType("HISTORY_REUSE");
        scheme.setSourcePartId("secret-history-part-id");
        scheme.setStatus("FINALIZED");
        scheme.setRuleVersion("RULE-V1");
        scheme.setSnapshotJson("{\"secretFinalSnapshot\":true}");
        scheme.setPricingSnapshotJson("{\"secretRuleJson\":true}");
        HistoryPart sourcePart = new HistoryPart();
        sourcePart.setId("secret-history-part-id");
        sourcePart.setPartNo("PART-001");
        sourcePart.setDrawingRevision("REV-B");
        sourcePart.setSourceNo("HISTORY-2026-001");
        doReturn(task).when(service).required("task-1");
        when(schemeMapper.selectList(any())).thenReturn(List.of(scheme));
        when(historyPartMapper.selectById("secret-history-part-id")).thenReturn(sourcePart);

        String responseJson = new ObjectMapper().writeValueAsString(service.detail("task-1"));

        assertThat(responseJson).contains(
                "scheme-1", "HISTORY_REUSE", "RULE-V1",
                "PART-001", "REV-B", "HISTORY-2026-001");
        assertThat(responseJson).doesNotContain(
                "sourcePartId", "secret-history-part-id",
                "snapshotJson", "pricingSnapshotJson", "secretFinalSnapshot", "secretRuleJson");
    }

    @Test
    void detailReturnsOnlySafePreviewMetadata() throws Exception {
        QuoteTask task = editableTask();
        task.setDrawingFileId("drawing-1");
        DrawingPreview preview = new DrawingPreview();
        preview.setTaskId("task-1");
        preview.setSourceFileId("drawing-1");
        preview.setPreviewFileId("secret-preview-file-id");
        preview.setPageNo(1);
        preview.setPageCount(1);
        preview.setWidth(1754);
        preview.setHeight(1240);
        preview.setSize(2048L);
        preview.setAnalysisGeneration(2);
        doReturn(task).when(service).required("task-1");
        when(previewService.list("task-1", "drawing-1")).thenReturn(List.of(preview));

        var detail = service.detail("task-1");
        String responseJson = new ObjectMapper().writeValueAsString(detail);

        assertThat(detail.getDrawingPreviews()).singleElement().satisfies(value -> {
            assertThat(value.getPageNo()).isEqualTo(1);
            assertThat(value.getWidth()).isEqualTo(1754);
            assertThat(value.getAnalysisGeneration()).isEqualTo(2);
        });
        assertThat(responseJson).doesNotContain("secret-preview-file-id", "previewFileId", "sourceFileId");
    }

    @Test
    void readsPreviewOnlyThroughCurrentTaskAndPrivateBusinessOwnership() {
        QuoteTask task = editableTask();
        task.setDrawingFileId("drawing-1");
        DrawingPreview preview = new DrawingPreview();
        preview.setPreviewFileId("preview-1");
        SysFile file = new SysFile();
        file.setId("preview-1");
        file.setBizType(DrawingPreviewService.PREVIEW_BIZ_TYPE);
        file.setBizId("task-1");
        doReturn(task).when(service).required("task-1");
        when(previewService.requiredPage("task-1", "drawing-1", 1)).thenReturn(preview);
        when(fileService.getById("preview-1")).thenReturn(file);

        assertThat(service.drawingPreviewFile("task-1", 1)).isSameAs(file);
    }

    @Test
    void replacingDrawingDeletesPreviousFileOnlyAfterItBecomesUnreferenced() {
        QuoteTask task = editableTask();
        task.setDrawingFileId("old-file");
        SysFile replacement = new SysFile();
        replacement.setId("new-file");
        replacement.setExt("pdf");
        replacement.setContentType("application/pdf");
        replacement.setSize(1024L);
        replacement.setBizType(QuoteService.DRAWING_BIZ_TYPE);
        replacement.setBizId("task-1");
        AttachDrawingDto dto = new AttachDrawingDto();
        dto.setFileId("new-file");
        doReturn(task).when(service).required("task-1");
        when(fileService.getById("new-file")).thenReturn(replacement);
        when(fileService.download("new-file"))
                .thenReturn(new ByteArrayInputStream("%PDF-1.7".getBytes()));
        when(fileReferenceChecker.checkReference("old-file")).thenReturn(Optional.empty());

        service.attachDrawing("task-1", dto, "operator-1");

        assertThat(task.getDrawingFileId()).isEqualTo("new-file");
        verify(analysisService).resetDerivedData("task-1");
        verify(fileCleanupService).deleteAfterCommit("old-file");
    }

    @Test
    void replacingDrawingKeepsPreviousFileWhenAnotherBusinessRecordStillReferencesIt() {
        QuoteTask task = editableTask();
        task.setDrawingFileId("shared-file");
        SysFile replacement = new SysFile();
        replacement.setId("new-file");
        replacement.setExt("pdf");
        replacement.setContentType("application/pdf");
        replacement.setSize(1024L);
        replacement.setBizType(QuoteService.DRAWING_BIZ_TYPE);
        replacement.setBizId("task-1");
        AttachDrawingDto dto = new AttachDrawingDto();
        dto.setFileId("new-file");
        doReturn(task).when(service).required("task-1");
        when(fileService.getById("new-file")).thenReturn(replacement);
        when(fileService.download("new-file"))
                .thenReturn(new ByteArrayInputStream("%PDF-1.7".getBytes()));
        when(fileReferenceChecker.checkReference("shared-file"))
                .thenReturn(Optional.of("历史零件仍在引用"));

        service.attachDrawing("task-1", dto, "operator-1");

        assertThat(task.getDrawingFileId()).isEqualTo("new-file");
        verify(fileCleanupService, never()).deleteAfterCommit("shared-file");
    }

    @Test
    void rejectsPdfExtensionWithNonPdfMimeTypeBeforeReadingFile() {
        QuoteTask task = editableTask();
        SysFile file = new SysFile();
        file.setId("file-1");
        file.setExt("pdf");
        file.setContentType("image/png");
        file.setSize(1024L);
        file.setBizType(QuoteService.DRAWING_BIZ_TYPE);
        file.setBizId("task-1");
        AttachDrawingDto dto = new AttachDrawingDto();
        dto.setFileId("file-1");
        doReturn(task).when(service).required("task-1");
        when(fileService.getById("file-1")).thenReturn(file);

        assertThatThrownBy(() -> service.attachDrawing("task-1", dto, "operator-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("文件MIME类型不是PDF");
        verify(fileService, never()).download("file-1");
    }

    @Test
    void rejectsPdfWithMissingMimeTypeBeforeReadingFile() {
        QuoteTask task = editableTask();
        SysFile file = new SysFile();
        file.setId("file-1");
        file.setExt("pdf");
        file.setSize(1024L);
        file.setBizType(QuoteService.DRAWING_BIZ_TYPE);
        file.setBizId("task-1");
        AttachDrawingDto dto = new AttachDrawingDto();
        dto.setFileId("file-1");
        doReturn(task).when(service).required("task-1");
        when(fileService.getById("file-1")).thenReturn(file);

        assertThatThrownBy(() -> service.attachDrawing("task-1", dto, "operator-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("文件MIME类型不是PDF");
        verify(fileService, never()).download("file-1");
    }

    @Test
    void repeatedAnalyzeRequestIsIdempotentWhileAnalysisIsRunning() {
        QuoteTask task = editableTask();
        task.setAnalysisStatus(QuoteAnalysisStatus.ANALYZING);
        task.setDrawingFileId("file-1");
        doReturn(task).when(service).required("task-1");

        assertThat(service.markAnalyzing("task-1", "operator-1")).isZero();
        verify(taskMapper, never()).update(any(), any());
        verify(reviewLogMapper, never()).insert(any(ReviewLog.class));
    }

    @Test
    void onlyDatabaseStateWinnerStartsConcurrentAnalysisGeneration() {
        QuoteTask task = editableTask();
        task.setAnalysisStatus(QuoteAnalysisStatus.UPLOADED);
        task.setAnalysisGeneration(3);
        task.setDrawingFileId("file-1");
        doReturn(task).when(service).required("task-1");
        when(taskMapper.update(any(), any())).thenReturn(1, 0);

        assertThat(service.markAnalyzing("task-1", "operator-1")).isEqualTo(4);
        assertThat(service.markAnalyzing("task-1", "operator-1")).isZero();

        ArgumentCaptor<ReviewLog> logCaptor = ArgumentCaptor.forClass(ReviewLog.class);
        verify(reviewLogMapper).insert(logCaptor.capture());
        assertThat(logCaptor.getValue().getAction()).isEqualTo("ANALYSIS_START");
        assertThat(logCaptor.getValue().getFromStatus()).isEqualTo("UPLOADED");
        assertThat(logCaptor.getValue().getToStatus()).isEqualTo("ANALYZING");
        assertThat(logCaptor.getValue().getOperatorId()).isEqualTo("operator-1");
        assertThat(logCaptor.getValue().getSnapshot()).contains("\"analysisGeneration\":4");
    }

    @Test
    void analysisInProgressRejectsBusinessEditsUntilCancelled() {
        QuoteTask task = editableTask();
        task.setAnalysisStatus(QuoteAnalysisStatus.ANALYZING);
        doReturn(task).when(service).required("task-1");
        QuoteUpdateDto dto = new QuoteUpdateDto();
        dto.setQuantity(10);

        assertThatThrownBy(() -> service.updateParameters("task-1", dto, "operator-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("分析中的任务只能查看或取消分析");
        assertThatThrownBy(() -> service.deleteDraft("task-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("分析中的任务请先取消分析");
    }

    @Test
    void creationCompensationDeletesOnlyPristineDraftOwnedByCurrentOperator() {
        QuoteTask task = pristineCreationDraft();
        when(taskMapper.selectOne(any())).thenReturn(task);
        doReturn(task).when(service).required("task-1");
        doReturn(true).when(service).removeById(task);

        service.deleteCreationDraft("task-1", "operator-1");

        verify(service).deleteDraft("task-1");
    }

    @Test
    void creationCompensationDeletesEveryUnreferencedUploadOwnedByTheDraft() {
        QuoteTask task = pristineCreationDraft();
        SysFile first = new SysFile();
        first.setId("file-1");
        SysFile second = new SysFile();
        second.setId("file-2");
        SysFile referenced = new SysFile();
        referenced.setId("file-3");
        when(taskMapper.selectOne(any())).thenReturn(task);
        when(fileService.list(org.mockito.ArgumentMatchers.<Wrapper<SysFile>>any()))
                .thenReturn(List.of(first, second, referenced));
        when(fileReferenceChecker.checkReference("file-1")).thenReturn(Optional.empty());
        when(fileReferenceChecker.checkReference("file-2")).thenReturn(Optional.empty());
        when(fileReferenceChecker.checkReference("file-3")).thenReturn(Optional.of("其他业务仍在引用"));
        doReturn(task).when(service).required("task-1");
        doReturn(true).when(service).removeById(task);

        service.deleteCreationDraft("task-1", "operator-1");

        verify(fileCleanupService).deleteAfterCommit("file-1");
        verify(fileCleanupService).deleteAfterCommit("file-2");
        verify(fileCleanupService, never()).deleteAfterCommit("file-3");
        verify(service).deleteDraft("task-1");
    }

    @Test
    void creationCompensationRejectsTaskCreatedByAnotherOperator() {
        QuoteTask task = pristineCreationDraft();
        task.setCreatedId("operator-2");
        when(taskMapper.selectOne(any())).thenReturn(task);

        assertThatThrownBy(() -> service.deleteCreationDraft("task-1", "operator-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("只能清理当前账号刚创建的测算任务");

        verify(service, never()).deleteDraft("task-1");
    }

    @Test
    void creationCompensationRejectsTaskThatAlreadyOwnsBusinessData() {
        QuoteTask task = pristineCreationDraft();
        task.setDrawingFileId("drawing-1");
        when(taskMapper.selectOne(any())).thenReturn(task);

        assertThatThrownBy(() -> service.deleteCreationDraft("task-1", "operator-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("当前任务已产生业务数据，不能作为创建失败补偿删除");

        verify(service, never()).deleteDraft("task-1");
    }

    @Test
    void creationCompensationRejectsTaskThatHasStartedAnalysisOrReview() {
        QuoteTask analyzed = pristineCreationDraft();
        analyzed.setAnalysisGeneration(1);
        when(taskMapper.selectOne(any())).thenReturn(analyzed);

        assertThatThrownBy(() -> service.deleteCreationDraft("analyzed-task", "operator-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("当前任务已产生业务数据，不能作为创建失败补偿删除");

        QuoteTask reviewed = pristineCreationDraft();
        reviewed.setReviewStatus(QuoteReviewStatus.REJECTED);
        when(taskMapper.selectOne(any())).thenReturn(reviewed);

        assertThatThrownBy(() -> service.deleteCreationDraft("reviewed-task", "operator-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("当前任务已产生业务数据，不能作为创建失败补偿删除");

        verify(service, never()).deleteDraft("analyzed-task");
        verify(service, never()).deleteDraft("reviewed-task");
    }

    @Test
    void draftCannotBypassDrawingAnalysisThroughFeatureConfirmation() {
        QuoteTask task = editableTask();
        task.setAnalysisStatus(QuoteAnalysisStatus.DRAFT);
        FeatureUpdateDto dto = new FeatureUpdateDto();
        dto.setPartNo("P-001");
        doReturn(task).when(service).required("task-1");

        assertThatThrownBy(() -> service.updateFeatures("task-1", dto, "operator-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("当前分析状态不能确认识别字段");
        verify(analysisService, never()).rebuildAfterManualConfirmation("task-1");
    }

    @Test
    void cancellingAnalysisInvalidatesGenerationAndCancelsRunningSnapshot() {
        QuoteTask task = editableTask();
        task.setAnalysisStatus(QuoteAnalysisStatus.ANALYZING);
        task.setAnalysisGeneration(4);
        task.setDrawingFileId("file-1");
        AnalysisSnapshot snapshot = new AnalysisSnapshot();
        snapshot.setId("snapshot-1");
        snapshot.setStatus("RUNNING");
        doReturn(task).when(service).required("task-1");
        when(snapshotMapper.selectList(any())).thenReturn(List.of(snapshot));

        service.cancelAnalysis("task-1", "operator-1");

        assertThat(task.getAnalysisGeneration()).isEqualTo(5);
        assertThat(task.getAnalysisStatus()).isEqualTo(QuoteAnalysisStatus.UPLOADED);
        assertThat(snapshot.getStatus()).isEqualTo("CANCELLED");
        verify(snapshotMapper).updateById(snapshot);
        ArgumentCaptor<ReviewLog> logCaptor = ArgumentCaptor.forClass(ReviewLog.class);
        verify(reviewLogMapper).insert(logCaptor.capture());
        assertThat(logCaptor.getValue().getAction()).isEqualTo("ANALYSIS_CANCEL");
        assertThat(logCaptor.getValue().getFromStatus()).isEqualTo("ANALYZING");
        assertThat(logCaptor.getValue().getToStatus()).isEqualTo("UPLOADED");
        assertThat(logCaptor.getValue().getOperatorId()).isEqualTo("operator-1");
    }

    @Test
    void cancellationLosingConcurrentStateChangeDoesNotTouchSnapshots() {
        QuoteTask task = editableTask();
        task.setAnalysisStatus(QuoteAnalysisStatus.ANALYZING);
        task.setAnalysisGeneration(4);
        task.setDrawingFileId("file-1");
        doReturn(task).when(service).required("task-1");
        when(taskMapper.update(any(), any())).thenReturn(0);

        assertThatThrownBy(() -> service.cancelAnalysis("task-1", "operator-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("分析状态已变化，请刷新后重试");

        verify(snapshotMapper, never()).selectList(any());
        verify(snapshotMapper, never()).updateById(any(AnalysisSnapshot.class));
        verify(reviewLogMapper, never()).insert(any(ReviewLog.class));
    }

    @Test
    void quantityChangeInvalidatesCalculatedSchemeAndStepAmounts() {
        QuoteTask task = editableTask();
        task.setSelectedSchemeId("scheme-1");
        task.setFinalAmount(new BigDecimal("500"));
        QuoteScheme scheme = new QuoteScheme();
        scheme.setId("scheme-1");
        scheme.setStatus("CALCULATED");
        scheme.setUntaxedAmount(new BigDecimal("500"));
        scheme.setOutsourcingAmount(new BigDecimal("20"));
        scheme.setOtherAmount(new BigDecimal("5"));
        QuoteStep step = new QuoteStep();
        step.setId("step-1");
        step.setRunRate(new BigDecimal("100"));
        step.setSetupRate(new BigDecimal("60"));
        step.setRateVersion("RATE-V1");
        step.setAmount(new BigDecimal("500"));
        doReturn(task).when(service).required("task-1");
        when(schemeMapper.selectList(any())).thenReturn(List.of(scheme));
        when(stepMapper.selectList(any())).thenReturn(List.of(step));
        QuoteUpdateDto dto = new QuoteUpdateDto();
        dto.setQuantity(50);
        dto.setQuoteType("PROCESSING_ONLY");

        service.updateParameters("task-1", dto, "operator-1");

        assertThat(task.getQuantity()).isEqualTo(50);
        assertThat(task.getSelectedSchemeId()).isNull();
        assertThat(task.getFinalAmount()).isNull();
        assertThat(scheme.getStatus()).isEqualTo("DRAFT");
        assertThat(scheme.getUntaxedAmount()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(scheme.getOutsourcingAmount()).isEqualByComparingTo("20");
        assertThat(scheme.getOtherAmount()).isEqualByComparingTo("5");
        assertThat(step.getRunRate()).isNull();
        assertThat(step.getSetupRate()).isNull();
        assertThat(step.getRateVersion()).isNull();
        assertThat(step.getAmount()).isEqualByComparingTo(BigDecimal.ZERO);
        verify(schemeMapper).updateById(scheme);
        verify(stepMapper).updateById(step);
    }

    @Test
    void updatingSchemeCostsInvalidatesCalculatedOutputButKeepsInputs() {
        QuoteTask task = editableTask();
        task.setSelectedSchemeId("scheme-1");
        QuoteScheme scheme = new QuoteScheme();
        scheme.setId("scheme-1");
        scheme.setTaskId("task-1");
        scheme.setStatus("CALCULATED");
        scheme.setUntaxedAmount(new BigDecimal("500"));
        doReturn(task).when(service).required("task-1");
        when(schemeMapper.selectById("scheme-1")).thenReturn(scheme);
        SchemeCostsDto dto = new SchemeCostsDto();
        dto.setOutsourcingAmount(new BigDecimal("20"));
        dto.setToolingAmount(new BigDecimal("10"));
        dto.setInspectionAmount(new BigDecimal("5"));
        dto.setOtherAmount(new BigDecimal("3"));

        service.updateSchemeCosts("scheme-1", dto, "operator-1");

        assertThat(scheme.getStatus()).isEqualTo("DRAFT");
        assertThat(scheme.getOutsourcingAmount()).isEqualByComparingTo("20");
        assertThat(scheme.getToolingAmount()).isEqualByComparingTo("10");
        assertThat(scheme.getInspectionAmount()).isEqualByComparingTo("5");
        assertThat(scheme.getOtherAmount()).isEqualByComparingTo("3");
        assertThat(scheme.getUntaxedAmount()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(task.getSelectedSchemeId()).isNull();
    }

    @Test
    void manuallySelectingHistoryPartCreatesCandidateAndRebuildsSchemes() {
        QuoteTask task = editableTask();
        HistoryPart historyPart = new HistoryPart();
        historyPart.setId("history-1");
        historyPart.setEnabled(true);
        doReturn(task).when(service).required("task-1");
        when(historyPartMapper.selectById("history-1")).thenReturn(historyPart);
        when(candidateMapper.selectList(any())).thenReturn(List.of());

        service.selectHistoryPart("task-1", "history-1", "operator-1");

        ArgumentCaptor<cc.oofo.biz.estimation.entity.SimilarCandidate> captor =
                ArgumentCaptor.forClass(cc.oofo.biz.estimation.entity.SimilarCandidate.class);
        verify(candidateMapper).insert(captor.capture());
        assertThat(captor.getValue().getReasonSnapshot()).isEqualTo("工艺员人工指定历史零件");
        assertThat(captor.getValue().getScore()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(captor.getValue().getSelected()).isTrue();
        verify(analysisService).replaceSchemeSource("task-1", "history-1");
    }

    @Test
    void reviewLogContainsStateSnapshot() {
        QuoteTask task = editableTask();
        task.setTaskNo("EST-001");
        task.setAnalysisStatus(QuoteAnalysisStatus.ANALYZED);
        task.setReviewStatus(QuoteReviewStatus.PENDING_REVIEW);
        task.setQuantity(10);
        doReturn(task).when(service).required("task-1");
        ReviewDto dto = new ReviewDto();
        dto.setApproved(true);
        ArgumentCaptor<ReviewLog> captor = ArgumentCaptor.forClass(ReviewLog.class);

        service.review("task-1", dto, "reviewer-1");

        verify(reviewLogMapper).insert(captor.capture());
        ReviewLog log = captor.getValue();
        assertThat(log.getSnapshot()).contains("\"taskNo\":\"EST-001\"");
        assertThat(log.getSnapshot()).contains("\"reviewStatus\":\"APPROVED\"");
    }

    @Test
    void withdrawingPendingReviewReturnsTaskToDraftAndWritesLog() {
        QuoteTask task = editableTask();
        task.setReviewStatus(QuoteReviewStatus.PENDING_REVIEW);
        doReturn(task).when(service).required("task-1");
        ArgumentCaptor<ReviewLog> captor = ArgumentCaptor.forClass(ReviewLog.class);

        service.withdraw("task-1", "operator-1");

        assertThat(task.getReviewStatus()).isEqualTo(QuoteReviewStatus.DRAFT);
        verify(reviewLogMapper).insert(captor.capture());
        assertThat(captor.getValue().getAction()).isEqualTo("WITHDRAW");
    }

    @Test
    void rejectsMissingReviewDecisionAsBusinessError() {
        QuoteTask task = editableTask();
        task.setReviewStatus(QuoteReviewStatus.PENDING_REVIEW);
        doReturn(task).when(service).required("task-1");

        assertThatThrownBy(() -> service.review("task-1", null, "reviewer-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("审核结果不能为空");
    }

    @Test
    void rejectsNullStepEntryAsBusinessError() {
        QuoteTask task = editableTask();
        QuoteScheme scheme = new QuoteScheme();
        scheme.setId("scheme-1");
        scheme.setTaskId("task-1");
        QuoteStepsSaveDto dto = new QuoteStepsSaveDto();
        dto.setSteps(java.util.Collections.singletonList(null));
        doReturn(task).when(service).required("task-1");
        when(schemeMapper.selectById("scheme-1")).thenReturn(scheme);

        assertThatThrownBy(() -> service.saveSteps("scheme-1", dto, "operator-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("工序不能为空");
    }

    @Test
    void savingUnchangedStepPreservesItsHistoryProvenance() {
        QuoteTask task = editableTask();
        QuoteScheme scheme = scheme("scheme-1");
        QuoteStep existing = step("step-1", "数控加工", "20", "5");
        existing.setSourceType("HISTORY");
        existing.setSourceRefId("history-step-1");
        existing.setConfidence(new BigDecimal("0.900000"));
        QuoteStepDto item = stepDto(existing);
        QuoteStepsSaveDto dto = new QuoteStepsSaveDto();
        dto.setSteps(List.of(item));
        doReturn(task).when(service).required("task-1");
        when(schemeMapper.selectById("scheme-1")).thenReturn(scheme);
        when(stepMapper.selectList(any())).thenReturn(List.of(existing));
        ArgumentCaptor<QuoteStep> captor = ArgumentCaptor.forClass(QuoteStep.class);

        service.saveSteps("scheme-1", dto, "operator-1");

        verify(stepMapper).insert(captor.capture());
        assertThat(captor.getValue().getSourceType()).isEqualTo("HISTORY");
        assertThat(captor.getValue().getSourceRefId()).isEqualTo("history-step-1");
        assertThat(captor.getValue().getConfidence()).isEqualByComparingTo("0.900000");
    }

    @Test
    void reviewRequiredStepMustBeExplicitlyConfirmedBeforePricing() {
        QuoteTask task = editableTask();
        QuoteScheme scheme = scheme("scheme-1");
        QuoteStep existing = step("step-1", "数控加工", "20", "5");
        existing.setSourceType("REVIEW_REQUIRED");
        existing.setSourceRefId("history-step-1");
        existing.setChangeReason("材料差异，工时需人工复核");
        QuoteStepDto item = stepDto(existing);
        QuoteStepsSaveDto dto = new QuoteStepsSaveDto();
        dto.setSteps(List.of(item));
        doReturn(task).when(service).required("task-1");
        when(schemeMapper.selectById("scheme-1")).thenReturn(scheme);
        when(stepMapper.selectList(any())).thenReturn(List.of(existing));
        ArgumentCaptor<QuoteStep> captor = ArgumentCaptor.forClass(QuoteStep.class);

        service.saveSteps("scheme-1", dto, "process-1");

        verify(stepMapper).insert(captor.capture());
        assertThat(captor.getValue().getSourceType()).isEqualTo("MANUAL_CONFIRMED");
        assertThat(captor.getValue().getSourceRefId()).isEqualTo("history-step-1");
        assertThat(captor.getValue().getConfidence()).isEqualByComparingTo(BigDecimal.ONE);
    }

    @Test
    void calculateRejectsUnconfirmedDifferenceSteps() {
        QuoteTask task = editableTask();
        QuoteScheme scheme = scheme("scheme-1");
        doReturn(task).when(service).required("task-1");
        when(schemeMapper.selectById("scheme-1")).thenReturn(scheme);
        when(stepMapper.selectCount(any())).thenReturn(1L);

        assertThatThrownBy(() -> service.calculate("scheme-1", "operator-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("方案存在待工艺员确认的差异工序，请逐项确认后再报价");
        verify(pricingService, never()).calculate(any(), any());
    }

    @Test
    void savingChangedStepRequiresReasonAndKeepsOriginalReference() {
        QuoteTask task = editableTask();
        QuoteScheme scheme = scheme("scheme-1");
        QuoteStep existing = step("step-1", "数控加工", "20", "5");
        existing.setSourceType("HISTORY");
        existing.setSourceRefId("history-step-1");
        QuoteStepDto item = stepDto(existing);
        item.setRunMinutes(new BigDecimal("25"));
        QuoteStepsSaveDto dto = new QuoteStepsSaveDto();
        dto.setSteps(List.of(item));
        doReturn(task).when(service).required("task-1");
        when(schemeMapper.selectById("scheme-1")).thenReturn(scheme);
        when(stepMapper.selectList(any())).thenReturn(List.of(existing));

        assertThatThrownBy(() -> service.saveSteps("scheme-1", dto, "operator-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("新增或修改工序必须填写调整原因");
        verify(stepMapper, never()).delete(any());

        item.setChangeReason("图纸公差更严，增加运行工时");
        ArgumentCaptor<QuoteStep> captor = ArgumentCaptor.forClass(QuoteStep.class);
        service.saveSteps("scheme-1", dto, "operator-1");
        verify(stepMapper).insert(captor.capture());
        assertThat(captor.getValue().getSourceType()).isEqualTo("MANUAL_CONFIRMED");
        assertThat(captor.getValue().getSourceRefId()).isEqualTo("history-step-1");
        assertThat(captor.getValue().getConfidence()).isEqualByComparingTo(BigDecimal.ONE);
    }

    @Test
    void savesStepPricingCoefficientsAndTraceableRuleCode() {
        QuoteTask task = editableTask();
        QuoteScheme scheme = scheme("scheme-1");
        QuoteStep existing = step("step-1", "数控加工", "20", "5");
        existing.setSourceType("HISTORY");
        existing.setSourceRefId("history-step-1");
        QuoteStepDto item = stepDto(existing);
        item.setMaterialCoefficient(new BigDecimal("1.2"));
        item.setDifficultyCoefficient(new BigDecimal("1.3"));
        item.setAdjustmentCoefficient(new BigDecimal("1.1"));
        item.setChangeRuleCode("RULE-STEP-001");
        item.setChangeReason("材料和结构难度变化");
        QuoteStepsSaveDto dto = new QuoteStepsSaveDto();
        dto.setSteps(List.of(item));
        doReturn(task).when(service).required("task-1");
        when(schemeMapper.selectById("scheme-1")).thenReturn(scheme);
        when(stepMapper.selectList(any())).thenReturn(List.of(existing));
        ArgumentCaptor<QuoteStep> captor = ArgumentCaptor.forClass(QuoteStep.class);

        service.saveSteps("scheme-1", dto, "operator-1");

        verify(stepMapper).insert(captor.capture());
        QuoteStep saved = captor.getValue();
        assertThat(saved.getMaterialCoefficient()).isEqualByComparingTo("1.2");
        assertThat(saved.getDifficultyCoefficient()).isEqualByComparingTo("1.3");
        assertThat(saved.getAdjustmentCoefficient()).isEqualByComparingTo("1.1");
        assertThat(saved.getChangeRuleCode()).isEqualTo("RULE-STEP-001");
        assertThat(saved.getSourceType()).isEqualTo("MANUAL_CONFIRMED");
        assertThat(saved.getSourceRefId()).isEqualTo("history-step-1");
    }

    @Test
    void rejectsNonPositiveStepPricingCoefficients() {
        QuoteTask task = editableTask();
        QuoteScheme scheme = scheme("scheme-1");
        QuoteStep existing = step("step-1", "数控加工", "20", "5");
        QuoteStepDto item = stepDto(existing);
        item.setMaterialCoefficient(BigDecimal.ZERO);
        item.setDifficultyCoefficient(BigDecimal.ONE);
        QuoteStepsSaveDto dto = new QuoteStepsSaveDto();
        dto.setSteps(List.of(item));
        doReturn(task).when(service).required("task-1");
        when(schemeMapper.selectById("scheme-1")).thenReturn(scheme);
        when(stepMapper.selectList(any())).thenReturn(List.of(existing));

        assertThatThrownBy(() -> service.saveSteps("scheme-1", dto, "operator-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("工序材料系数必须大于0");

        item.setMaterialCoefficient(BigDecimal.ONE);
        item.setDifficultyCoefficient(BigDecimal.ZERO);
        assertThatThrownBy(() -> service.saveSteps("scheme-1", dto, "operator-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("工序难度系数必须大于0");
        verify(stepMapper, never()).delete(any());
    }

    @Test
    void deletingExistingStepRequiresAndPersistsRemovalReason() {
        QuoteTask task = editableTask();
        QuoteScheme scheme = scheme("scheme-1");
        QuoteStep retained = step("step-1", "粗加工", "20", "5");
        QuoteStep removed = step("step-2", "旧检验", "5", "0");
        QuoteStepsSaveDto dto = new QuoteStepsSaveDto();
        dto.setSteps(List.of(stepDto(retained)));
        doReturn(task).when(service).required("task-1");
        when(schemeMapper.selectById("scheme-1")).thenReturn(scheme);
        when(stepMapper.selectList(any())).thenReturn(List.of(retained, removed));

        assertThatThrownBy(() -> service.saveSteps("scheme-1", dto, "operator-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("删除已有工序必须填写删除原因");
        verify(stepMapper, never()).delete(any());

        QuoteStepsSaveDto.RemovedStep removal = new QuoteStepsSaveDto.RemovedStep();
        removal.setId("step-2");
        removal.setReason("新图纸取消该检验要求");
        dto.setRemovedSteps(List.of(removal));
        service.saveSteps("scheme-1", dto, "operator-1");

        assertThat(removed.getSourceType()).isEqualTo("MANUAL_REMOVED");
        assertThat(removed.getChangeReason()).isEqualTo("新图纸取消该检验要求");
        assertThat(removed.getConfidence()).isEqualByComparingTo(BigDecimal.ONE);
        verify(stepMapper).updateById(removed);
    }

    @Test
    void finalizedQuoteCanBeArchivedAsTraceableHistoryOnce() {
        QuoteTask task = editableTask();
        task.setReviewStatus(QuoteReviewStatus.FINALIZED);
        task.setSelectedSchemeId("scheme-1");
        task.setPartNo("P-001");
        task.setTaskNo("EST-001");
        task.setQuantity(2);
        QuoteScheme scheme = new QuoteScheme();
        scheme.setId("scheme-1");
        scheme.setUnitUntaxedAmount(new BigDecimal("174.24"));
        QuoteStep quoteStep = new QuoteStep();
        quoteStep.setSeqNo(1);
        quoteStep.setProcessName("数控加工");
        quoteStep.setAmount(new BigDecimal("180"));
        doReturn(task).when(service).required("task-1");
        when(historyPartMapper.selectOne(any())).thenReturn(null);
        when(schemeMapper.selectById("scheme-1")).thenReturn(scheme);
        when(stepMapper.selectList(any())).thenReturn(List.of(quoteStep));
        when(historyPartMapper.insert(any(HistoryPart.class))).thenAnswer(invocation -> {
            ((HistoryPart) invocation.getArgument(0)).setId("history-1");
            return 1;
        });
        ArgumentCaptor<HistoryPart> partCaptor = ArgumentCaptor.forClass(HistoryPart.class);
        ArgumentCaptor<HistoryStep> stepCaptor = ArgumentCaptor.forClass(HistoryStep.class);

        String historyId = service.archiveHistory("task-1", "operator-1");

        assertThat(historyId).isEqualTo("history-1");
        verify(historyPartMapper).insert(partCaptor.capture());
        assertThat(partCaptor.getValue().getSourceTaskId()).isEqualTo("task-1");
        assertThat(partCaptor.getValue().getHistoricalPrice()).isEqualByComparingTo("174.24");
        verify(historyStepMapper).insert(stepCaptor.capture());
        assertThat(stepCaptor.getValue().getHistoricalUnitPrice()).isEqualByComparingTo("90.0000");
        ArgumentCaptor<ReviewLog> logCaptor = ArgumentCaptor.forClass(ReviewLog.class);
        verify(reviewLogMapper).insert(logCaptor.capture());
        assertThat(logCaptor.getValue().getAction()).isEqualTo("ARCHIVE_HISTORY");
        assertThat(logCaptor.getValue().getOperatorId()).isEqualTo("operator-1");
    }

    @Test
    void rejectsUnsupportedQuoteType() {
        QuoteCreateDto dto = new QuoteCreateDto();
        dto.setQuantity(1);
        dto.setQuoteType("UNKNOWN");

        assertThatThrownBy(() -> service.create(dto))
                .isInstanceOf(BizException.class)
                .hasMessage("报价类型无效");
    }

    @Test
    void rejectsNegativeMaterialInputsWhenCreatingQuote() {
        QuoteCreateDto dto = new QuoteCreateDto();
        dto.setQuantity(1);
        dto.setMaterialCost(new BigDecimal("-0.01"));

        assertThatThrownBy(() -> service.create(dto))
                .isInstanceOf(BizException.class)
                .hasMessage("材料成本不能小于0");

        dto.setMaterialCost(BigDecimal.ZERO);
        dto.setBlankWeightKg(new BigDecimal("-0.01"));
        assertThatThrownBy(() -> service.create(dto))
                .isInstanceOf(BizException.class)
                .hasMessage("单件毛坯重量不能小于0");
    }

    @Test
    void rejectsNegativeMaterialInputsWhenConfirmingFeatures() {
        FeatureUpdateDto dto = new FeatureUpdateDto();
        dto.setPartNo("P-001");
        dto.setMaterialCost(new BigDecimal("-1"));
        doReturn(editableTask()).when(service).required("task-1");

        assertThatThrownBy(() -> service.updateFeatures("task-1", dto, "operator-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("材料成本不能小于0");

        dto.setMaterialCost(BigDecimal.ZERO);
        dto.setBlankWeightKg(new BigDecimal("-1"));
        assertThatThrownBy(() -> service.updateFeatures("task-1", dto, "operator-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("单件毛坯重量不能小于0");
    }

    @Test
    void deletesOnlyUnattachedDrawingOwnedByCurrentTask() {
        QuoteTask task = editableTask();
        SysFile file = new SysFile();
        file.setId("file-1");
        file.setBizType(QuoteService.DRAWING_BIZ_TYPE);
        file.setBizId("task-1");
        doReturn(task).when(service).required("task-1");
        when(fileService.getById("file-1")).thenReturn(file);
        when(fileReferenceChecker.checkReference("file-1")).thenReturn(Optional.empty());

        service.deleteUnattachedDrawing("task-1", "file-1");

        verify(fileCleanupService).deleteAfterCommit("file-1");
    }

    @Test
    void refusesToDeleteDrawingReferencedByBusinessData() {
        QuoteTask task = editableTask();
        SysFile file = new SysFile();
        file.setId("file-1");
        file.setBizType(QuoteService.DRAWING_BIZ_TYPE);
        file.setBizId("task-1");
        doReturn(task).when(service).required("task-1");
        when(fileService.getById("file-1")).thenReturn(file);
        when(fileReferenceChecker.checkReference("file-1")).thenReturn(Optional.of("报价任务仍在引用"));

        assertThatThrownBy(() -> service.deleteUnattachedDrawing("task-1", "file-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("文件已被业务引用，不能作为未关联文件清理");
        verify(fileCleanupService, never()).deleteAfterCommit("file-1");
    }

    @Test
    void calculationWritesBusinessAuditTimelineEntry() {
        QuoteTask task = editableTask();
        QuoteScheme scheme = new QuoteScheme();
        scheme.setId("scheme-1");
        scheme.setTaskId("task-1");
        scheme.setName("历史工艺复用方案");
        scheme.setUntaxedAmount(new BigDecimal("123.45"));
        doReturn(task).when(service).required("task-1");
        when(schemeMapper.selectById("scheme-1")).thenReturn(scheme);
        when(schemeMapper.selectList(any())).thenReturn(List.of(scheme));
        QuoteStep step = new QuoteStep();
        step.setId("step-1");
        step.setSourceType("HISTORY");
        step.setSourceRefId("history-step-1");
        when(stepMapper.selectList(any())).thenReturn(List.of(step));
        when(pricingService.calculate(task, scheme)).thenReturn(scheme);
        ArgumentCaptor<ReviewLog> captor = ArgumentCaptor.forClass(ReviewLog.class);

        service.calculate("scheme-1", "operator-1");

        verify(reviewLogMapper).insert(captor.capture());
        assertThat(captor.getValue().getAction()).isEqualTo("CALCULATE");
        assertThat(captor.getValue().getComment()).contains("123.45");
        assertThat(captor.getValue().getSnapshot()).contains("\"schemeType\"");
        assertThat(captor.getValue().getSnapshot()).contains("\"sourceRefId\":\"history-step-1\"");
        assertThat(captor.getValue().getSnapshot()).doesNotContain("snapshotJson");
    }

    @Test
    void finalizedQuoteExportWritesBusinessAuditTimelineEntry() {
        QuoteTask task = editableTask();
        task.setReviewStatus(QuoteReviewStatus.FINALIZED);
        task.setSelectedSchemeId("scheme-1");
        task.setTaskNo("EST-001");
        task.setPartNo("=HYPERLINK(\"https://example.invalid\")");
        QuoteScheme scheme = new QuoteScheme();
        scheme.setId("scheme-1");
        scheme.setUntaxedAmount(new BigDecimal("100"));
        scheme.setUnitUntaxedAmount(new BigDecimal("10"));
        scheme.setMaterialPriceVersion("MAT-V1");
        scheme.setInspectionAmount(new BigDecimal("5"));
        QuoteStep step = new QuoteStep();
        step.setSeqNo(1);
        step.setProcessName("数控车削");
        step.setEquipmentCode("LATHE-01");
        step.setMachineClass("车削");
        step.setRunMinutes(new BigDecimal("30"));
        step.setSetupMinutes(new BigDecimal("20"));
        step.setMaterialCoefficient(new BigDecimal("1.100000"));
        step.setDifficultyCoefficient(new BigDecimal("1.200000"));
        step.setAdjustmentCoefficient(new BigDecimal("1.300000"));
        step.setChangeRuleCode("RULE-THREAD");
        step.setRunRate(new BigDecimal("80"));
        step.setSetupRate(new BigDecimal("60"));
        step.setRunCost(new BigDecimal("40"));
        step.setSetupCost(new BigDecimal("20"));
        step.setRateVersion("RATE-V1");
        step.setSourceType("RULE_ADJUSTED");
        step.setChangeReason("螺纹精度提高");
        step.setConfidence(new BigDecimal("0.850000"));
        step.setAmount(new BigDecimal("85.8"));
        doReturn(task).when(service).required("task-1");
        when(schemeMapper.selectById("scheme-1")).thenReturn(scheme);
        when(stepMapper.selectList(any())).thenReturn(List.of(step));
        ArgumentCaptor<ReviewLog> captor = ArgumentCaptor.forClass(ReviewLog.class);

        byte[] content = service.exportCsv("task-1", "operator-1");

        String csv = new String(content);
        assertThat(csv).contains("EST-001", "未税总价", "费用项", "检验费", "材料价格版本",
                "MAT-V1", "'=HYPERLINK", "材料系数", "难度系数", "人工调整系数", "变更规则编号",
                "运行费用", "准备费用", "RULE-THREAD", "RATE-V1", "螺纹精度提高");
        String[] lines = csv.split("\\r\\n");
        assertThat(lines[0].split(",", -1)).hasSize(15);
        assertThat(lines[1].split(",", -1)).hasSize(15);
        assertThat(lines[6].split(",", -1)).hasSize(19);
        assertThat(lines[7].split(",", -1)).hasSize(19);
        verify(reviewLogMapper).insert(captor.capture());
        assertThat(captor.getValue().getAction()).isEqualTo("EXPORT");
        assertThat(captor.getValue().getOperatorId()).isEqualTo("operator-1");
        verify(fileService).upload(content, "EST-001-加工报价.csv", "text/csv;charset=UTF-8",
                QuoteService.EXPORT_BIZ_TYPE, "task-1");
    }

    @Test
    void finalizationStoresSafeSnapshotAndRejectsFurtherMutation() {
        QuoteTask task = editableTask();
        task.setTaskNo("EST-001");
        task.setReviewStatus(QuoteReviewStatus.APPROVED);
        task.setSelectedSchemeId("scheme-1");
        QuoteScheme scheme = new QuoteScheme();
        scheme.setId("scheme-1");
        scheme.setTaskId("task-1");
        scheme.setName("历史复用");
        scheme.setSchemeType("HISTORY_REUSE");
        scheme.setStatus("CALCULATED");
        scheme.setRuleVersion("RULE-V1");
        scheme.setPricingSnapshotJson("{\"internalRule\":true}");
        scheme.setUntaxedAmount(new BigDecimal("100"));
        scheme.setUnitUntaxedAmount(new BigDecimal("10"));
        doReturn(task).when(service).required("task-1");
        when(schemeMapper.selectById("scheme-1")).thenReturn(scheme);
        when(schemeMapper.selectList(any())).thenReturn(List.of(scheme));
        when(stepMapper.selectList(any())).thenReturn(List.of());

        service.finalizeQuote("task-1", "reviewer-1");

        assertThat(task.getReviewStatus()).isEqualTo(QuoteReviewStatus.FINALIZED);
        assertThat(task.getFinalAmount()).isEqualByComparingTo("100");
        assertThat(scheme.getStatus()).isEqualTo("FINALIZED");
        assertThat(scheme.getSnapshotJson()).contains("\"taskNo\":\"EST-001\"")
                .contains("\"reviewStatus\":\"FINALIZED\"")
                .doesNotContain("snapshotJson", "pricingSnapshotJson", "internalRule");
        String frozenSnapshot = scheme.getSnapshotJson();
        QuoteUpdateDto update = new QuoteUpdateDto();
        update.setQuantity(20);

        assertThatThrownBy(() -> service.updateParameters("task-1", update, "operator-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("当前审核状态不允许修改");
        assertThat(scheme.getSnapshotJson()).isEqualTo(frozenSnapshot);
    }

    @Test
    void rejectsCopyBeforeQuoteIsFinalized() {
        QuoteTask task = editableTask();
        doReturn(task).when(service).required("task-1");

        assertThatThrownBy(() -> service.copyVersion("task-1", "operator-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("只有已定稿报价可以复制新版本");
    }

    @Test
    void archiveDuplicateKeyIsReportedAsAlreadyArchived() {
        QuoteTask task = editableTask();
        task.setReviewStatus(QuoteReviewStatus.FINALIZED);
        task.setSelectedSchemeId("scheme-1");
        QuoteScheme scheme = scheme("scheme-1");
        doReturn(task).when(service).required("task-1");
        when(historyPartMapper.selectOne(any())).thenReturn(null);
        when(schemeMapper.selectById("scheme-1")).thenReturn(scheme);
        when(historyPartMapper.insert(any(HistoryPart.class)))
                .thenThrow(new DuplicateKeyException("Duplicate entry for key 'uk_est_history_source_task'"));

        assertThatThrownBy(() -> service.archiveHistory("task-1", "operator-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("当前报价已沉淀历史样本");
        verify(reviewLogMapper, never()).insert(any(ReviewLog.class));
    }

    @Test
    void archivePartRevisionDuplicateRequiresRevisionOrDisableStrategy() {
        QuoteTask task = editableTask();
        task.setReviewStatus(QuoteReviewStatus.FINALIZED);
        task.setSelectedSchemeId("scheme-1");
        task.setPartNo("P-001");
        task.setDrawingRevision("A");
        QuoteScheme scheme = scheme("scheme-1");
        doReturn(task).when(service).required("task-1");
        when(historyPartMapper.selectOne(any())).thenReturn(null);
        when(schemeMapper.selectById("scheme-1")).thenReturn(scheme);
        when(historyPartMapper.insert(any(HistoryPart.class))).thenThrow(new DuplicateKeyException(
                "Duplicate entry 'P-001-A' for key 'uk_est_history_part_revision'"));

        assertThatThrownBy(() -> service.archiveHistory("task-1", "operator-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("同零件号/版次已有有效历史，请先修订或停用现有历史记录");
        verify(reviewLogMapper, never()).insert(any(ReviewLog.class));
    }

    @Test
    void copyVersionClonesLatestSuccessfulAnalysisAndWritesBothTimelines() {
        QuoteTask source = editableTask();
        source.setTaskNo("EST-001");
        source.setReviewStatus(QuoteReviewStatus.FINALIZED);
        source.setAnalysisGeneration(7);
        source.setVersion(1);
        AnalysisSnapshot sourceSnapshot = new AnalysisSnapshot();
        sourceSnapshot.setId("snapshot-1");
        sourceSnapshot.setTaskId("task-1");
        sourceSnapshot.setAnalysisGeneration(6);
        sourceSnapshot.setStatus("SUCCESS");
        sourceSnapshot.setProvider("pdf-text");
        sourceSnapshot.setNormalizedResult("{\"partNo\":\"P-001\"}");
        doReturn(source).when(service).required("task-1");
        when(taskMapper.selectOne(any())).thenReturn(null);
        when(snapshotMapper.selectOne(any())).thenReturn(sourceSnapshot);
        org.mockito.Mockito.doAnswer(invocation -> {
            QuoteTask target = invocation.getArgument(0);
            target.setId("task-2");
            return true;
        }).when(service).save(any(QuoteTask.class));
        ArgumentCaptor<QuoteTask> taskCaptor = ArgumentCaptor.forClass(QuoteTask.class);
        ArgumentCaptor<AnalysisSnapshot> snapshotCaptor = ArgumentCaptor.forClass(AnalysisSnapshot.class);
        ArgumentCaptor<ReviewLog> logCaptor = ArgumentCaptor.forClass(ReviewLog.class);

        String targetId = service.copyVersion("task-1", "operator-1");

        assertThat(targetId).isEqualTo("task-2");
        verify(service).save(taskCaptor.capture());
        QuoteTask target = taskCaptor.getValue();
        assertThat(target.getAnalysisStatus()).isEqualTo(QuoteAnalysisStatus.ANALYZED);
        assertThat(target.getAnalysisGeneration()).isEqualTo(6);
        assertThat(target.getReviewStatus()).isEqualTo(QuoteReviewStatus.DRAFT);
        assertThat(target.getSourceTaskId()).isEqualTo("task-1");
        assertThat(source.getReviewStatus()).isEqualTo(QuoteReviewStatus.FINALIZED);
        verify(snapshotMapper).insert(snapshotCaptor.capture());
        assertThat(snapshotCaptor.getValue().getTaskId()).isEqualTo("task-2");
        assertThat(snapshotCaptor.getValue().getAnalysisGeneration()).isEqualTo(6);
        assertThat(snapshotCaptor.getValue().getStatus()).isEqualTo("SUCCESS");
        assertThat(snapshotCaptor.getValue().getProvider()).isEqualTo("pdf-text");
        verify(reviewLogMapper, org.mockito.Mockito.times(2)).insert(logCaptor.capture());
        assertThat(logCaptor.getAllValues()).extracting(ReviewLog::getAction)
                .containsExactly("VERSION_COPY", "VERSION_CREATE");
        assertThat(logCaptor.getAllValues()).extracting(ReviewLog::getOperatorId)
                .containsOnly("operator-1");
    }

    @Test
    void copyVersionRejectsAnotherActiveDirectChild() {
        QuoteTask source = editableTask();
        source.setReviewStatus(QuoteReviewStatus.FINALIZED);
        QuoteTask activeChild = editableTask();
        activeChild.setId("task-2");
        activeChild.setSourceTaskId("task-1");
        doReturn(source).when(service).required("task-1");
        when(taskMapper.selectOne(any())).thenReturn(activeChild);

        assertThatThrownBy(() -> service.copyVersion("task-1", "operator-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("当前报价已有活动的新版本，请先处理后再复制");
        verify(snapshotMapper, never()).insert(any(AnalysisSnapshot.class));
    }

    @Test
    void staleParameterEditCannotRestoreDraftAfterSubmitWins() {
        QuoteTask task = editableTask();
        QuoteUpdateDto dto = new QuoteUpdateDto();
        dto.setQuantity(20);
        doReturn(task).when(service).required("task-1");
        when(taskMapper.update(any(), any())).thenAnswer(invocation -> {
            com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<?> update = invocation.getArgument(1);
            String sql = update.getSqlSegment();
            return sql.contains("analysis_status") && sql.contains("review_status") ? 0 : 1;
        });

        assertThatThrownBy(() -> service.updateParameters("task-1", dto, "operator-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("任务状态已变化，请刷新后重试");
        verify(reviewLogMapper, never()).insert(any(ReviewLog.class));
    }

    @Test
    void staleSubmitCannotPublishAfterEditInvalidatesSelectedScheme() {
        QuoteTask task = editableTask();
        task.setSelectedSchemeId("scheme-1");
        QuoteScheme scheme = scheme("scheme-1");
        scheme.setStatus("CALCULATED");
        doReturn(task).when(service).required("task-1");
        when(schemeMapper.selectById("scheme-1")).thenReturn(scheme);

        service.confirmProcess("task-1", "scheme-1", "process-1");
        org.mockito.Mockito.clearInvocations(taskMapper, reviewLogMapper);

        when(taskMapper.update(any(), any())).thenAnswer(invocation -> {
            com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<?> update = invocation.getArgument(1);
            return update.getSqlSegment().contains("selected_scheme_id") ? 0 : 1;
        });

        assertThatThrownBy(() -> service.submit("task-1", "operator-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("任务状态已变化，请刷新后重试");
        assertThat(task.getReviewStatus()).isEqualTo(QuoteReviewStatus.DRAFT);
        verify(reviewLogMapper, never()).insert(any(ReviewLog.class));
    }

    @Test
    void reviewCasConflictKeepsLoadedStatusAndDoesNotWriteTimeline() {
        QuoteTask task = editableTask();
        task.setReviewStatus(QuoteReviewStatus.PENDING_REVIEW);
        ReviewDto dto = new ReviewDto();
        dto.setApproved(true);
        doReturn(task).when(service).required("task-1");
        when(taskMapper.update(any(), any())).thenReturn(0);

        assertThatThrownBy(() -> service.review("task-1", dto, "reviewer-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("任务状态已变化，请刷新后重试");
        assertThat(task.getReviewStatus()).isEqualTo(QuoteReviewStatus.PENDING_REVIEW);
        verify(reviewLogMapper, never()).insert(any(ReviewLog.class));
    }

    @Test
    void finalizingNewVersionAtomicallyVoidsDirectSource() {
        QuoteTask target = editableTask();
        target.setReviewStatus(QuoteReviewStatus.APPROVED);
        target.setSelectedSchemeId("scheme-1");
        target.setSourceTaskId("source-1");
        QuoteTask source = editableTask();
        source.setId("source-1");
        source.setTaskNo("EST-001");
        source.setReviewStatus(QuoteReviewStatus.FINALIZED);
        QuoteScheme scheme = scheme("scheme-1");
        scheme.setName("历史复用");
        scheme.setSchemeType("HISTORY_REUSE");
        scheme.setStatus("CALCULATED");
        scheme.setUntaxedAmount(new BigDecimal("100"));
        scheme.setUnitUntaxedAmount(new BigDecimal("10"));
        doReturn(target).when(service).required("task-1");
        when(taskMapper.selectById("source-1")).thenReturn(source);
        when(schemeMapper.selectById("scheme-1")).thenReturn(scheme);
        when(schemeMapper.selectList(any())).thenReturn(List.of(scheme));
        when(stepMapper.selectList(any())).thenReturn(List.of());
        ArgumentCaptor<ReviewLog> logCaptor = ArgumentCaptor.forClass(ReviewLog.class);

        service.finalizeQuote("task-1", "reviewer-1");

        assertThat(target.getReviewStatus()).isEqualTo(QuoteReviewStatus.FINALIZED);
        assertThat(source.getReviewStatus()).isEqualTo(QuoteReviewStatus.VOIDED);
        verify(taskMapper, org.mockito.Mockito.times(2)).update(any(), any());
        verify(reviewLogMapper, org.mockito.Mockito.times(2)).insert(logCaptor.capture());
        ReviewLog superseded = logCaptor.getAllValues().stream()
                .filter(log -> "SUPERSEDED".equals(log.getAction())).findFirst().orElseThrow();
        assertThat(superseded.getTaskId()).isEqualTo("source-1");
        assertThat(superseded.getComment()).isEqualTo("被新版本取代");
        assertThat(superseded.getOperatorId()).isEqualTo("reviewer-1");
    }

    private static QuoteTask editableTask() {
        QuoteTask task = new QuoteTask();
        task.setId("task-1");
        task.setReviewStatus(QuoteReviewStatus.DRAFT);
        task.setAnalysisStatus(QuoteAnalysisStatus.ANALYZED);
        task.setQuantity(10);
        task.setQuoteType("PROCESSING_ONLY");
        return task;
    }

    private static QuoteTask pristineCreationDraft() {
        QuoteTask task = editableTask();
        task.setCreatedId("operator-1");
        task.setAnalysisStatus(QuoteAnalysisStatus.DRAFT);
        task.setAnalysisGeneration(0);
        return task;
    }

    private static QuoteScheme scheme(String id) {
        QuoteScheme scheme = new QuoteScheme();
        scheme.setId(id);
        scheme.setTaskId("task-1");
        return scheme;
    }

    private static QuoteStep step(String id, String name, String runMinutes, String setupMinutes) {
        QuoteStep step = new QuoteStep();
        step.setId(id);
        step.setSchemeId("scheme-1");
        step.setProcessName(name);
        step.setRunMinutes(new BigDecimal(runMinutes));
        step.setSetupMinutes(new BigDecimal(setupMinutes));
        step.setMaterialCoefficient(BigDecimal.ONE);
        step.setDifficultyCoefficient(BigDecimal.ONE);
        step.setAdjustmentCoefficient(BigDecimal.ONE);
        return step;
    }

    private static QuoteStepDto stepDto(QuoteStep step) {
        QuoteStepDto dto = new QuoteStepDto();
        dto.setId(step.getId());
        dto.setProcessName(step.getProcessName());
        dto.setRunMinutes(step.getRunMinutes());
        dto.setSetupMinutes(step.getSetupMinutes());
        dto.setMaterialCoefficient(step.getMaterialCoefficient());
        dto.setDifficultyCoefficient(step.getDifficultyCoefficient());
        dto.setAdjustmentCoefficient(step.getAdjustmentCoefficient());
        dto.setChangeRuleCode(step.getChangeRuleCode());
        dto.setChangeReason(step.getChangeReason());
        return dto;
    }
}
