package cc.oofo.biz.estimation.dto;

import java.time.LocalDate;

import lombok.Data;

@Data
public class TimeFeedbackEvaluationQuery {
    private long page = 1;
    private long pageSize = 20;
    private String category;
    private String processName;
    private LocalDate occurredFrom;
    private LocalDate occurredTo;
}
