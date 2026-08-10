package cc.oofo.biz.estimation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import cc.oofo.biz.estimation.dto.TimeFeedbackEvaluationDto;
import cc.oofo.biz.estimation.dto.TimeFeedbackEvaluationQuery;
import cc.oofo.biz.estimation.mapper.TimeFeedbackEvaluationMapper;
import cc.oofo.framework.exception.BizException;

@ExtendWith(MockitoExtension.class)
class TimeFeedbackEvaluationServiceTest {
    @Mock private TimeFeedbackEvaluationMapper mapper;

    @Test
    void rejectsReversedOccurredDateRange() {
        TimeFeedbackEvaluationService service = new TimeFeedbackEvaluationService(mapper);
        TimeFeedbackEvaluationQuery query = new TimeFeedbackEvaluationQuery();
        query.setOccurredFrom(LocalDate.of(2026, 7, 2));
        query.setOccurredTo(LocalDate.of(2026, 7, 1));

        assertThatThrownBy(() -> service.page(query))
                .isInstanceOf(BizException.class)
                .hasMessage("实际工时开始日期不能晚于结束日期");
    }

    @Test
    void normalizesFiltersAndBoundsEvaluationPageSize() {
        TimeFeedbackEvaluationService service = new TimeFeedbackEvaluationService(mapper);
        TimeFeedbackEvaluationQuery query = new TimeFeedbackEvaluationQuery();
        query.setPage(0);
        query.setPageSize(1000);
        query.setCategory(" 轴类 ");
        query.setProcessName(" 数控铣 ");
        when(mapper.selectEvaluationPage(any(), any())).thenAnswer(invocation -> invocation.getArgument(0));
        ArgumentCaptor<Page<TimeFeedbackEvaluationDto.Row>> pageCaptor = ArgumentCaptor.forClass(Page.class);
        ArgumentCaptor<TimeFeedbackEvaluationQuery> queryCaptor =
                ArgumentCaptor.forClass(TimeFeedbackEvaluationQuery.class);

        service.page(query);

        verify(mapper).selectEvaluationPage(pageCaptor.capture(), queryCaptor.capture());
        assertThat(pageCaptor.getValue().getCurrent()).isEqualTo(1);
        assertThat(pageCaptor.getValue().getSize()).isEqualTo(100);
        assertThat(queryCaptor.getValue().getCategory()).isEqualTo("轴类");
        assertThat(queryCaptor.getValue().getProcessName()).isEqualTo("数控铣");
    }

    @Test
    void returnsZeroSummaryWhenThereAreNoConfirmedFeedbackSamples() {
        TimeFeedbackEvaluationService service = new TimeFeedbackEvaluationService(mapper);
        when(mapper.selectEvaluationSummary(any())).thenReturn(null);

        TimeFeedbackEvaluationDto.Summary summary =
                service.summary(new TimeFeedbackEvaluationQuery());

        assertThat(summary.getTaskCount()).isZero();
        assertThat(summary.getFeedbackCount()).isZero();
        assertThat(summary.getRunMape()).isNull();
        assertThat(summary.getSetupMape()).isNull();
    }

    @Test
    void normalizesNullableAggregateCountsForAnEmptyFilteredResult() {
        TimeFeedbackEvaluationService service = new TimeFeedbackEvaluationService(mapper);
        TimeFeedbackEvaluationDto.Summary aggregate = TimeFeedbackEvaluationDto.Summary.empty();
        aggregate.setRunEvaluableCount(null);
        aggregate.setSetupEvaluableCount(null);
        when(mapper.selectEvaluationSummary(any())).thenReturn(aggregate);

        TimeFeedbackEvaluationDto.Summary summary =
                service.summary(new TimeFeedbackEvaluationQuery());

        assertThat(summary.getRunEvaluableCount()).isZero();
        assertThat(summary.getSetupEvaluableCount()).isZero();
    }
}
