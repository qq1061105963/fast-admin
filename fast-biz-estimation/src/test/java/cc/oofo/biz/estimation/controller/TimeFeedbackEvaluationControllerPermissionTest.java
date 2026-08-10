package cc.oofo.biz.estimation.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import cc.oofo.biz.estimation.dto.TimeFeedbackEvaluationDto;
import cc.oofo.biz.estimation.dto.TimeFeedbackEvaluationQuery;
import cc.oofo.biz.estimation.service.TimeFeedbackEvaluationService;
import cn.dev33.satoken.stp.StpUtil;

class TimeFeedbackEvaluationControllerPermissionTest {
    @Test
    void evaluationPageAndSummaryUseIndependentReadPermission() {
        TimeFeedbackEvaluationService service = mock(TimeFeedbackEvaluationService.class);
        TimeFeedbackEvaluationController controller = new TimeFeedbackEvaluationController(service);
        TimeFeedbackEvaluationQuery query = new TimeFeedbackEvaluationQuery();
        org.mockito.Mockito.when(service.page(query))
                .thenReturn(new Page<TimeFeedbackEvaluationDto.Row>());

        try (var stp = mockStatic(StpUtil.class)) {
            controller.page(query);
            controller.summary(query);

            stp.verify(() -> StpUtil.checkPermission("estimation:feedback:evaluate"),
                    org.mockito.Mockito.times(2));
            verify(service).page(query);
            verify(service).summary(query);
        }
    }
}
