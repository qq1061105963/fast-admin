package cc.oofo.biz.estimation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.fasterxml.jackson.databind.ObjectMapper;

import cc.oofo.biz.estimation.dto.QuoteUpdateDto;
import cc.oofo.biz.estimation.entity.QuoteScheme;
import cc.oofo.biz.estimation.entity.QuoteStep;
import cc.oofo.biz.estimation.entity.QuoteTask;
import cc.oofo.biz.estimation.entity.ReviewLog;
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
import cc.oofo.system.file.service.SysFileService;

@ExtendWith(MockitoExtension.class)
class ProcessConfirmationServiceTest {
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
    void selectedCalculatedSchemeCanBeConfirmedAndThenSubmitted() {
        QuoteTask task = task();
        QuoteScheme scheme = scheme();
        QuoteStep step = step();
        doReturn(task).when(service).required("task-1");
        when(schemeMapper.selectById("scheme-1")).thenReturn(scheme);
        when(stepMapper.selectList(any())).thenReturn(List.of(step));
        when(schemeMapper.selectList(any())).thenReturn(List.of(scheme));
        ArgumentCaptor<ReviewLog> logCaptor = ArgumentCaptor.forClass(ReviewLog.class);

        service.confirmProcess("task-1", "scheme-1", "process-1");

        assertThat(task.getProcessConfirmedSchemeId()).isEqualTo("scheme-1");
        assertThat(task.getProcessConfirmedBy()).isEqualTo("process-1");
        assertThat(task.getProcessConfirmedAt()).isNotNull();
        assertThat(task.getProcessConfirmationSnapshotJson())
                .contains("\"schemeId\":\"scheme-1\"")
                .contains("\"processName\":\"精铣\"")
                .contains("\"runMinutes\":12.0000")
                .doesNotContain("runRate", "amount");

        service.submit("task-1", "operator-1");

        assertThat(task.getReviewStatus()).isEqualTo(QuoteReviewStatus.PENDING_REVIEW);
        verify(reviewLogMapper, org.mockito.Mockito.times(2)).insert(logCaptor.capture());
        assertThat(logCaptor.getAllValues()).extracting(ReviewLog::getAction)
                .containsExactly("PROCESS_CONFIRM", "SUBMIT");
    }

    @Test
    void submitRejectsAQuoteWithoutIndependentProcessConfirmation() {
        QuoteTask task = task();
        QuoteScheme scheme = scheme();
        doReturn(task).when(service).required("task-1");
        when(schemeMapper.selectById("scheme-1")).thenReturn(scheme);

        assertThatThrownBy(() -> service.submit("task-1", "operator-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("所选方案尚未完成工艺确认");

        verify(taskMapper, never()).update(any(), any());
        verify(reviewLogMapper, never()).insert(any(ReviewLog.class));
    }

    @Test
    void submitRejectsAStaleProcessSnapshot() {
        QuoteTask task = task();
        task.setProcessConfirmedSchemeId("scheme-1");
        task.setProcessConfirmedBy("process-1");
        task.setProcessConfirmedAt(Timestamp.from(Instant.now()));
        task.setProcessConfirmationSnapshotJson("{}");
        QuoteScheme scheme = scheme();
        doReturn(task).when(service).required("task-1");
        when(schemeMapper.selectById("scheme-1")).thenReturn(scheme);
        when(stepMapper.selectList(any())).thenReturn(List.of(step()));

        assertThatThrownBy(() -> service.submit("task-1", "operator-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("工艺确认已失效，请重新确认");

        verify(taskMapper, never()).update(any(), any());
        verify(reviewLogMapper, never()).insert(any(ReviewLog.class));
    }

    @Test
    void changingQuoteInputsClearsAnExistingProcessConfirmation() {
        QuoteTask task = task();
        task.setProcessConfirmedSchemeId("scheme-1");
        task.setProcessConfirmedBy("process-1");
        task.setProcessConfirmedAt(Timestamp.from(Instant.now()));
        task.setProcessConfirmationSnapshotJson("snapshot");
        QuoteUpdateDto dto = new QuoteUpdateDto();
        dto.setQuantity(20);
        dto.setQuoteType("PROCESSING_ONLY");
        doReturn(task).when(service).required("task-1");

        service.updateParameters("task-1", dto, "operator-1");

        assertThat(task.getProcessConfirmedSchemeId()).isNull();
        assertThat(task.getProcessConfirmedBy()).isNull();
        assertThat(task.getProcessConfirmedAt()).isNull();
        assertThat(task.getProcessConfirmationSnapshotJson()).isNull();
    }

    @Test
    void internalProcessSnapshotIsNotExposedByTaskJson() throws Exception {
        QuoteTask task = task();
        task.setProcessConfirmedSchemeId("scheme-1");
        task.setProcessConfirmedBy("process-1");
        task.setProcessConfirmedAt(Timestamp.from(Instant.now()));
        task.setProcessConfirmationSnapshotJson("secret-process-snapshot");

        String json = new ObjectMapper().writeValueAsString(task);

        assertThat(json).contains("processConfirmedSchemeId", "processConfirmedBy", "processConfirmedAt");
        assertThat(json).doesNotContain("processConfirmationSnapshotJson", "secret-process-snapshot");
    }

    private static QuoteTask task() {
        QuoteTask task = new QuoteTask();
        task.setId("task-1");
        task.setTaskNo("EST-001");
        task.setReviewStatus(QuoteReviewStatus.DRAFT);
        task.setAnalysisStatus(QuoteAnalysisStatus.ANALYZED);
        task.setAnalysisGeneration(3);
        task.setDrawingFileId("drawing-1");
        task.setPartNo("P-001");
        task.setDrawingRevision("A");
        task.setMaterialCode("45STEEL");
        task.setDimensions("100x50");
        task.setQuantity(10);
        task.setQuoteType("PROCESSING_ONLY");
        task.setSelectedSchemeId("scheme-1");
        task.setSelectedSchemeType("HISTORY_REUSE");
        return task;
    }

    private static QuoteScheme scheme() {
        QuoteScheme scheme = new QuoteScheme();
        scheme.setId("scheme-1");
        scheme.setTaskId("task-1");
        scheme.setSchemeType("HISTORY_REUSE");
        scheme.setSourcePartId("history-1");
        scheme.setName("历史工艺复用方案");
        scheme.setStatus("CALCULATED");
        return scheme;
    }

    private static QuoteStep step() {
        QuoteStep step = new QuoteStep();
        step.setId("step-1");
        step.setSchemeId("scheme-1");
        step.setSeqNo(1);
        step.setProcessName("精铣");
        step.setMachineClass("CNC");
        step.setEquipmentCode("CNC-01");
        step.setRunMinutes(new BigDecimal("12.0000"));
        step.setSetupMinutes(new BigDecimal("5.0000"));
        step.setMaterialCoefficient(BigDecimal.ONE);
        step.setDifficultyCoefficient(BigDecimal.ONE);
        step.setAdjustmentCoefficient(BigDecimal.ONE);
        step.setSourceType("MANUAL_CONFIRMED");
        step.setSourceRefId("history-step-1");
        step.setChangeReason("工艺员确认");
        step.setConfidence(BigDecimal.ONE);
        step.setRunRate(new BigDecimal("100"));
        step.setAmount(new BigDecimal("200"));
        return step;
    }
}
