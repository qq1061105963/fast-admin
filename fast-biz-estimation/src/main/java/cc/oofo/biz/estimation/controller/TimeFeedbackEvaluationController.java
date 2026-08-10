package cc.oofo.biz.estimation.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cc.oofo.biz.estimation.dto.TimeFeedbackEvaluationDto;
import cc.oofo.biz.estimation.dto.TimeFeedbackEvaluationQuery;
import cc.oofo.biz.estimation.service.TimeFeedbackEvaluationService;
import cc.oofo.framework.web.response.Ps;
import cc.oofo.framework.web.response.Rs;
import cn.dev33.satoken.stp.StpUtil;
import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
@RequestMapping("/estimation/evaluation/time-feedback")
public class TimeFeedbackEvaluationController {
    private final TimeFeedbackEvaluationService service;

    @GetMapping
    public Ps<TimeFeedbackEvaluationDto.Row> page(TimeFeedbackEvaluationQuery query) {
        check();
        return Ps.ok(service.page(query));
    }

    @GetMapping("/summary")
    public Rs<TimeFeedbackEvaluationDto.Summary> summary(TimeFeedbackEvaluationQuery query) {
        check();
        return Rs.ok(service.summary(query));
    }

    private static void check() {
        StpUtil.checkPermission("estimation:feedback:evaluate");
    }
}
