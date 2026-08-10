package cc.oofo.biz.estimation.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import cc.oofo.biz.estimation.dto.TimeFeedbackEvaluationDto;
import cc.oofo.biz.estimation.dto.TimeFeedbackEvaluationQuery;

@Mapper
public interface TimeFeedbackEvaluationMapper {
    Page<TimeFeedbackEvaluationDto.Row> selectEvaluationPage(
            Page<TimeFeedbackEvaluationDto.Row> page,
            @Param("query") TimeFeedbackEvaluationQuery query);

    TimeFeedbackEvaluationDto.Summary selectEvaluationSummary(
            @Param("query") TimeFeedbackEvaluationQuery query);
}
