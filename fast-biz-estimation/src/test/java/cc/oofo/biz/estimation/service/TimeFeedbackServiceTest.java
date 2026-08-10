package cc.oofo.biz.estimation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.fasterxml.jackson.databind.ObjectMapper;

import cc.oofo.biz.estimation.dto.TimeFeedbackSaveDto;
import cc.oofo.biz.estimation.entity.QuoteScheme;
import cc.oofo.biz.estimation.entity.QuoteStep;
import cc.oofo.biz.estimation.entity.QuoteTask;
import cc.oofo.biz.estimation.entity.ReviewLog;
import cc.oofo.biz.estimation.entity.TimeFeedback;
import cc.oofo.biz.estimation.enums.QuoteReviewStatus;
import cc.oofo.biz.estimation.mapper.QuoteSchemeMapper;
import cc.oofo.biz.estimation.mapper.QuoteStepMapper;
import cc.oofo.biz.estimation.mapper.QuoteTaskMapper;
import cc.oofo.biz.estimation.mapper.ReviewLogMapper;
import cc.oofo.biz.estimation.mapper.TimeFeedbackMapper;
import cc.oofo.framework.exception.BizException;

@ExtendWith(MockitoExtension.class)
class TimeFeedbackServiceTest {
    @Mock private QuoteTaskMapper taskMapper;
    @Mock private QuoteSchemeMapper schemeMapper;
    @Mock private QuoteStepMapper stepMapper;
    @Mock private TimeFeedbackMapper feedbackMapper;
    @Mock private ReviewLogMapper reviewLogMapper;
    private TimeFeedbackService service;

    @BeforeEach
    void setUp() {
        service = new TimeFeedbackService(taskMapper, schemeMapper, stepMapper,
                feedbackMapper, reviewLogMapper, new ObjectMapper().findAndRegisterModules());
    }

    @Test
    void onlyFinalizedQuoteCanReceiveActualTimeFeedback() {
        QuoteTask task = task(QuoteReviewStatus.APPROVED);
        when(taskMapper.selectById("task-1")).thenReturn(task);

        assertThatThrownBy(() -> service.save("task-1", saveDto(item("step-1", 10, "120", "30")),
                "operator-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("只有已定稿报价可以回填实际工时");

        verify(feedbackMapper, never()).insert(any(TimeFeedback.class));
    }

    @Test
    void snapshotsPredictedTotalsAndCalculatesTraceableErrorRates() {
        QuoteTask task = task(QuoteReviewStatus.FINALIZED);
        QuoteScheme scheme = scheme();
        QuoteStep step = step("step-1", 1, "数控铣", "10", "20");
        when(taskMapper.selectById("task-1")).thenReturn(task);
        when(schemeMapper.selectById("scheme-1")).thenReturn(scheme);
        when(stepMapper.selectList(any())).thenReturn(List.of(step));
        when(feedbackMapper.selectOne(any())).thenReturn(null);
        ArgumentCaptor<TimeFeedback> feedbackCaptor = ArgumentCaptor.forClass(TimeFeedback.class);
        ArgumentCaptor<ReviewLog> logCaptor = ArgumentCaptor.forClass(ReviewLog.class);

        service.save("task-1", saveDto(item("step-1", 10, "120", "30")), "operator-1");

        verify(feedbackMapper).insert(feedbackCaptor.capture());
        TimeFeedback feedback = feedbackCaptor.getValue();
        assertThat(feedback.getPredictedRunMinutesPerPiece()).isEqualByComparingTo("10");
        assertThat(feedback.getPredictedRunTotalMinutes()).isEqualByComparingTo("100");
        assertThat(feedback.getPredictedSetupMinutes()).isEqualByComparingTo("20");
        assertThat(feedback.getRunErrorRate()).isEqualByComparingTo("0.200000");
        assertThat(feedback.getSetupErrorRate()).isEqualByComparingTo("0.500000");
        assertThat(feedback.getOperatorId()).isEqualTo("operator-1");
        verify(reviewLogMapper).insert(logCaptor.capture());
        assertThat(logCaptor.getValue().getAction()).isEqualTo("TIME_FEEDBACK");
        assertThat(logCaptor.getValue().getSnapshot()).contains("step-1", "120", "0.200000");
    }

    @Test
    void rejectsStepOutsideTheFinalizedSelectedScheme() {
        when(taskMapper.selectById("task-1")).thenReturn(task(QuoteReviewStatus.FINALIZED));
        when(schemeMapper.selectById("scheme-1")).thenReturn(scheme());
        when(stepMapper.selectList(any())).thenReturn(List.of(step("step-1", 1, "数控铣", "10", "20")));

        assertThatThrownBy(() -> service.save("task-1", saveDto(item("other-step", 10, "120", "30")),
                "operator-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("实际工时工序不属于当前定稿方案");
    }

    @Test
    void zeroPredictionKeepsErrorRateUndefinedInsteadOfDividingByZero() {
        when(taskMapper.selectById("task-1")).thenReturn(task(QuoteReviewStatus.FINALIZED));
        when(schemeMapper.selectById("scheme-1")).thenReturn(scheme());
        when(stepMapper.selectList(any())).thenReturn(List.of(step("step-1", 1, "检验", "0", "0")));
        ArgumentCaptor<TimeFeedback> captor = ArgumentCaptor.forClass(TimeFeedback.class);

        service.save("task-1", saveDto(item("step-1", 10, "5", "2")), "operator-1");

        verify(feedbackMapper).insert(captor.capture());
        assertThat(captor.getValue().getRunErrorRate()).isNull();
        assertThat(captor.getValue().getSetupErrorRate()).isNull();
    }

    @Test
    void detailAggregatesOnlyCoveredStepsAndReportsCoverage() {
        QuoteTask task = task(QuoteReviewStatus.FINALIZED);
        QuoteStep first = step("step-1", 1, "数控铣", "10", "20");
        QuoteStep second = step("step-2", 2, "检验", "5", "10");
        TimeFeedback feedback = new TimeFeedback();
        feedback.setId("feedback-1");
        feedback.setTaskId("task-1");
        feedback.setSchemeId("scheme-1");
        feedback.setStepId("step-1");
        feedback.setCompletedQuantity(10);
        feedback.setPredictedRunMinutesPerPiece(new BigDecimal("10"));
        feedback.setPredictedRunTotalMinutes(new BigDecimal("100"));
        feedback.setPredictedSetupMinutes(new BigDecimal("20"));
        feedback.setActualRunTotalMinutes(new BigDecimal("120"));
        feedback.setActualSetupMinutes(new BigDecimal("30"));
        feedback.setRunErrorRate(new BigDecimal("0.2"));
        feedback.setSetupErrorRate(new BigDecimal("0.5"));
        when(taskMapper.selectById("task-1")).thenReturn(task);
        when(schemeMapper.selectById("scheme-1")).thenReturn(scheme());
        when(stepMapper.selectList(any())).thenReturn(List.of(first, second));
        when(feedbackMapper.selectList(any())).thenReturn(List.of(feedback));

        var detail = service.detail("task-1");

        assertThat(detail.getItems()).hasSize(2);
        assertThat(detail.getSummary().getStepCount()).isEqualTo(2);
        assertThat(detail.getSummary().getFeedbackCount()).isEqualTo(1);
        assertThat(detail.getSummary().getCoverageRate()).isEqualByComparingTo("0.500000");
        assertThat(detail.getSummary().getRunErrorRate()).isEqualByComparingTo("0.200000");
        assertThat(detail.getSummary().getSetupErrorRate()).isEqualByComparingTo("0.500000");
    }

    private static QuoteTask task(QuoteReviewStatus status) {
        QuoteTask task = new QuoteTask();
        task.setId("task-1");
        task.setTaskNo("Q-001");
        task.setReviewStatus(status);
        task.setSelectedSchemeId("scheme-1");
        task.setQuantity(10);
        return task;
    }

    private static QuoteScheme scheme() {
        QuoteScheme scheme = new QuoteScheme();
        scheme.setId("scheme-1");
        scheme.setTaskId("task-1");
        return scheme;
    }

    private static QuoteStep step(String id, int seqNo, String name, String run, String setup) {
        QuoteStep step = new QuoteStep();
        step.setId(id);
        step.setSchemeId("scheme-1");
        step.setSeqNo(seqNo);
        step.setProcessName(name);
        step.setRunMinutes(new BigDecimal(run));
        step.setSetupMinutes(new BigDecimal(setup));
        return step;
    }

    private static TimeFeedbackSaveDto saveDto(TimeFeedbackSaveDto.Item item) {
        TimeFeedbackSaveDto dto = new TimeFeedbackSaveDto();
        dto.setItems(List.of(item));
        return dto;
    }

    private static TimeFeedbackSaveDto.Item item(String stepId, int quantity,
            String run, String setup) {
        TimeFeedbackSaveDto.Item item = new TimeFeedbackSaveDto.Item();
        item.setStepId(stepId);
        item.setCompletedQuantity(quantity);
        item.setActualRunTotalMinutes(new BigDecimal(run));
        item.setActualSetupMinutes(new BigDecimal(setup));
        item.setOccurredAt(LocalDate.now());
        item.setRemark("首件生产反馈");
        return item;
    }
}
