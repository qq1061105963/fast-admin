package cc.oofo.biz.estimation.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import cc.oofo.biz.estimation.dto.TimeFeedbackEvaluationDto;
import cc.oofo.biz.estimation.dto.TimeFeedbackEvaluationQuery;
import cc.oofo.biz.estimation.mapper.TimeFeedbackEvaluationMapper;
import cc.oofo.framework.exception.BizException;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class TimeFeedbackEvaluationService {
    private static final long DEFAULT_PAGE_SIZE = 20;
    private static final long MAX_PAGE_SIZE = 100;

    private final TimeFeedbackEvaluationMapper mapper;

    @Transactional(readOnly = true)
    public Page<TimeFeedbackEvaluationDto.Row> page(TimeFeedbackEvaluationQuery query) {
        TimeFeedbackEvaluationQuery normalized = normalize(query);
        Page<TimeFeedbackEvaluationDto.Row> page = new Page<>(normalized.getPage(),
                normalized.getPageSize());
        return mapper.selectEvaluationPage(page, normalized);
    }

    @Transactional(readOnly = true)
    public TimeFeedbackEvaluationDto.Summary summary(TimeFeedbackEvaluationQuery query) {
        TimeFeedbackEvaluationDto.Summary result = mapper.selectEvaluationSummary(normalize(query));
        if (result == null) return TimeFeedbackEvaluationDto.Summary.empty();
        if (result.getRunEvaluableCount() == null) result.setRunEvaluableCount(0L);
        if (result.getSetupEvaluableCount() == null) result.setSetupEvaluableCount(0L);
        return result;
    }

    private static TimeFeedbackEvaluationQuery normalize(TimeFeedbackEvaluationQuery query) {
        TimeFeedbackEvaluationQuery value = query == null ? new TimeFeedbackEvaluationQuery() : query;
        if (value.getOccurredFrom() != null && value.getOccurredTo() != null
                && value.getOccurredFrom().isAfter(value.getOccurredTo())) {
            throw new BizException("实际工时开始日期不能晚于结束日期");
        }
        value.setPage(Math.max(value.getPage(), 1));
        long pageSize = value.getPageSize() <= 0 ? DEFAULT_PAGE_SIZE : value.getPageSize();
        value.setPageSize(Math.min(pageSize, MAX_PAGE_SIZE));
        value.setCategory(trimToNull(value.getCategory()));
        value.setProcessName(trimToNull(value.getProcessName()));
        return value;
    }

    private static String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
