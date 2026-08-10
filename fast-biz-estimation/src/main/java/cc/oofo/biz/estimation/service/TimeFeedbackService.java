package cc.oofo.biz.estimation.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.ObjectMapper;

import cc.oofo.biz.estimation.dto.TimeFeedbackDetailDto;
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
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class TimeFeedbackService {
    private static final int MAX_ITEMS = 100;

    private final QuoteTaskMapper taskMapper;
    private final QuoteSchemeMapper schemeMapper;
    private final QuoteStepMapper stepMapper;
    private final TimeFeedbackMapper feedbackMapper;
    private final ReviewLogMapper reviewLogMapper;
    private final ObjectMapper objectMapper;

    @Transactional
    public void save(String taskId, TimeFeedbackSaveDto dto, String operatorId) {
        QuoteTask task = requiredTask(taskId);
        if (task.getReviewStatus() != QuoteReviewStatus.FINALIZED) {
            throw new BizException("只有已定稿报价可以回填实际工时");
        }
        List<TimeFeedbackSaveDto.Item> items = dto == null ? null : dto.getItems();
        if (items == null || items.isEmpty()) throw new BizException("实际工时不能为空");
        if (items.size() > MAX_ITEMS) throw new BizException("单次最多回填100道工序");
        QuoteScheme scheme = requiredSelectedScheme(task);
        Map<String, QuoteStep> steps = selectedSteps(scheme.getId()).stream()
                .collect(Collectors.toMap(QuoteStep::getId, Function.identity()));
        Set<String> submittedStepIds = new HashSet<>();
        List<TimeFeedback> saved = new ArrayList<>();
        for (TimeFeedbackSaveDto.Item item : items) {
            validateItem(item);
            if (!submittedStepIds.add(item.getStepId())) throw new BizException("实际工时工序不能重复");
            QuoteStep step = steps.get(item.getStepId());
            if (step == null) throw new BizException("实际工时工序不属于当前定稿方案");
            TimeFeedback feedback = feedbackMapper.selectOne(Wrappers.<TimeFeedback>lambdaQuery()
                    .eq(TimeFeedback::getTaskId, taskId)
                    .eq(TimeFeedback::getStepId, step.getId()).last("LIMIT 1"));
            boolean created = feedback == null;
            if (created) feedback = new TimeFeedback();
            fill(feedback, task, scheme, step, item, operatorId);
            if (created) feedbackMapper.insert(feedback);
            else feedbackMapper.updateById(feedback);
            saved.add(feedback);
        }
        writeAuditLog(task, saved, operatorId);
    }

    @Transactional(readOnly = true)
    public TimeFeedbackDetailDto detail(String taskId) {
        QuoteTask task = requiredTask(taskId);
        if (task.getSelectedSchemeId() == null) return emptyDetail();
        QuoteScheme scheme = requiredSelectedScheme(task);
        List<QuoteStep> steps = selectedSteps(scheme.getId());
        List<TimeFeedback> feedbacks = feedbackMapper.selectList(Wrappers.<TimeFeedback>lambdaQuery()
                .eq(TimeFeedback::getTaskId, taskId)
                .eq(TimeFeedback::getSchemeId, scheme.getId()));
        Map<String, TimeFeedback> feedbackByStep = feedbacks.stream()
                .collect(Collectors.toMap(TimeFeedback::getStepId, Function.identity(), (first, ignored) -> first));
        List<TimeFeedbackDetailDto.Item> items = steps.stream()
                .map(step -> item(step, feedbackByStep.get(step.getId()))).toList();
        return TimeFeedbackDetailDto.builder().items(items).summary(summary(steps.size(), feedbacks)).build();
    }

    private QuoteTask requiredTask(String taskId) {
        QuoteTask task = taskMapper.selectById(taskId);
        if (task == null) throw new BizException("测算任务不存在");
        return task;
    }

    private QuoteScheme requiredSelectedScheme(QuoteTask task) {
        if (task.getSelectedSchemeId() == null) throw new BizException("任务尚未选择定稿方案");
        QuoteScheme scheme = schemeMapper.selectById(task.getSelectedSchemeId());
        if (scheme == null || !task.getId().equals(scheme.getTaskId())) {
            throw new BizException("定稿方案不存在或不属于当前任务");
        }
        return scheme;
    }

    private List<QuoteStep> selectedSteps(String schemeId) {
        return stepMapper.selectList(Wrappers.<QuoteStep>lambdaQuery()
                .eq(QuoteStep::getSchemeId, schemeId).orderByAsc(QuoteStep::getSeqNo));
    }

    private static void validateItem(TimeFeedbackSaveDto.Item item) {
        if (item == null || item.getStepId() == null || item.getStepId().isBlank()) {
            throw new BizException("实际工时工序不能为空");
        }
        if (item.getCompletedQuantity() == null || item.getCompletedQuantity() <= 0) {
            throw new BizException("实际完成数量必须大于0");
        }
        if (negative(item.getActualRunTotalMinutes()) || negative(item.getActualSetupMinutes())) {
            throw new BizException("实际工时不能为负数");
        }
        if (item.getActualRunTotalMinutes() == null || item.getActualSetupMinutes() == null) {
            throw new BizException("实际运行总工时和准结工时不能为空");
        }
        if (item.getOccurredAt() != null && item.getOccurredAt().isAfter(LocalDate.now())) {
            throw new BizException("实际工时发生日期不能晚于今天");
        }
    }

    private static void fill(TimeFeedback feedback, QuoteTask task, QuoteScheme scheme,
            QuoteStep step, TimeFeedbackSaveDto.Item item, String operatorId) {
        BigDecimal predictedPerPiece = nvl(step.getRunMinutes());
        BigDecimal predictedRunTotal = predictedPerPiece.multiply(BigDecimal.valueOf(item.getCompletedQuantity()));
        BigDecimal predictedSetup = nvl(step.getSetupMinutes());
        feedback.setTaskId(task.getId());
        feedback.setSchemeId(scheme.getId());
        feedback.setStepId(step.getId());
        feedback.setSeqNo(step.getSeqNo());
        feedback.setProcessName(step.getProcessName());
        feedback.setCompletedQuantity(item.getCompletedQuantity());
        feedback.setPredictedRunMinutesPerPiece(predictedPerPiece);
        feedback.setPredictedRunTotalMinutes(predictedRunTotal);
        feedback.setPredictedSetupMinutes(predictedSetup);
        feedback.setActualRunTotalMinutes(item.getActualRunTotalMinutes());
        feedback.setActualSetupMinutes(item.getActualSetupMinutes());
        feedback.setRunErrorRate(errorRate(item.getActualRunTotalMinutes(), predictedRunTotal));
        feedback.setSetupErrorRate(errorRate(item.getActualSetupMinutes(), predictedSetup));
        feedback.setOccurredAt(item.getOccurredAt() == null ? LocalDate.now() : item.getOccurredAt());
        feedback.setOperatorId(operatorId);
        feedback.setRemark(limit(item.getRemark(), 1000));
    }

    private void writeAuditLog(QuoteTask task, List<TimeFeedback> saved, String operatorId) {
        ReviewLog log = new ReviewLog();
        log.setTaskId(task.getId());
        log.setAction("TIME_FEEDBACK");
        log.setFromStatus(task.getReviewStatus().name());
        log.setToStatus(task.getReviewStatus().name());
        log.setOperatorId(operatorId);
        log.setComment("回填实际工时，共" + saved.size() + "道工序");
        try {
            Map<String, Object> snapshot = new LinkedHashMap<>();
            snapshot.put("taskId", task.getId());
            snapshot.put("taskNo", task.getTaskNo());
            snapshot.put("selectedSchemeId", task.getSelectedSchemeId());
            snapshot.put("feedback", saved);
            log.setSnapshot(objectMapper.writeValueAsString(snapshot));
        } catch (Exception e) {
            throw new BizException("实际工时审核快照生成失败");
        }
        reviewLogMapper.insert(log);
    }

    private static TimeFeedbackDetailDto.Item item(QuoteStep step, TimeFeedback feedback) {
        if (feedback == null) {
            return TimeFeedbackDetailDto.Item.builder().stepId(step.getId()).seqNo(step.getSeqNo())
                    .processName(step.getProcessName())
                    .predictedRunMinutesPerPiece(nvl(step.getRunMinutes()))
                    .predictedSetupMinutes(nvl(step.getSetupMinutes())).build();
        }
        return TimeFeedbackDetailDto.Item.builder().id(feedback.getId()).stepId(step.getId())
                .seqNo(feedback.getSeqNo()).processName(feedback.getProcessName())
                .completedQuantity(feedback.getCompletedQuantity())
                .predictedRunMinutesPerPiece(feedback.getPredictedRunMinutesPerPiece())
                .predictedRunTotalMinutes(feedback.getPredictedRunTotalMinutes())
                .predictedSetupMinutes(feedback.getPredictedSetupMinutes())
                .actualRunTotalMinutes(feedback.getActualRunTotalMinutes())
                .actualSetupMinutes(feedback.getActualSetupMinutes())
                .runErrorRate(feedback.getRunErrorRate()).setupErrorRate(feedback.getSetupErrorRate())
                .occurredAt(feedback.getOccurredAt()).operatorId(feedback.getOperatorId())
                .remark(feedback.getRemark()).build();
    }

    private static TimeFeedbackDetailDto.Summary summary(int stepCount, List<TimeFeedback> feedbacks) {
        BigDecimal predictedRun = sum(feedbacks, TimeFeedback::getPredictedRunTotalMinutes);
        BigDecimal actualRun = sum(feedbacks, TimeFeedback::getActualRunTotalMinutes);
        BigDecimal predictedSetup = sum(feedbacks, TimeFeedback::getPredictedSetupMinutes);
        BigDecimal actualSetup = sum(feedbacks, TimeFeedback::getActualSetupMinutes);
        BigDecimal coverage = stepCount == 0 ? BigDecimal.ZERO : BigDecimal.valueOf(feedbacks.size())
                .divide(BigDecimal.valueOf(stepCount), 6, RoundingMode.HALF_UP);
        return TimeFeedbackDetailDto.Summary.builder().stepCount(stepCount).feedbackCount(feedbacks.size())
                .coverageRate(coverage).predictedRunTotalMinutes(predictedRun)
                .actualRunTotalMinutes(actualRun).predictedSetupMinutes(predictedSetup)
                .actualSetupMinutes(actualSetup).runErrorRate(errorRate(actualRun, predictedRun))
                .setupErrorRate(errorRate(actualSetup, predictedSetup)).build();
    }

    private static BigDecimal sum(List<TimeFeedback> feedbacks,
            Function<TimeFeedback, BigDecimal> getter) {
        return feedbacks.stream().map(getter).map(TimeFeedbackService::nvl)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static TimeFeedbackDetailDto emptyDetail() {
        return TimeFeedbackDetailDto.builder().items(List.of())
                .summary(summary(0, List.of())).build();
    }

    private static BigDecimal errorRate(BigDecimal actual, BigDecimal predicted) {
        if (predicted == null || predicted.compareTo(BigDecimal.ZERO) == 0) return null;
        return nvl(actual).subtract(predicted).divide(predicted, 6, RoundingMode.HALF_UP);
    }

    private static BigDecimal nvl(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private static boolean negative(BigDecimal value) {
        return value != null && value.signum() < 0;
    }

    private static String limit(String value, int maxLength) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.length() <= maxLength ? trimmed : trimmed.substring(0, maxLength);
    }
}
