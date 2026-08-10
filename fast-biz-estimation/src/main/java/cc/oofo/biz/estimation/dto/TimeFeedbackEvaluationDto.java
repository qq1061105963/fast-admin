package cc.oofo.biz.estimation.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import lombok.Data;

public final class TimeFeedbackEvaluationDto {
    private TimeFeedbackEvaluationDto() {
    }

    @Data
    public static class Row {
        private String id;
        private String taskId;
        private String taskNo;
        private String partNo;
        private String partName;
        private String category;
        private Integer seqNo;
        private String processName;
        private Integer completedQuantity;
        private BigDecimal predictedRunMinutesPerPiece;
        private BigDecimal predictedRunTotalMinutes;
        private BigDecimal actualRunTotalMinutes;
        private BigDecimal runErrorRate;
        private BigDecimal predictedSetupMinutes;
        private BigDecimal actualSetupMinutes;
        private BigDecimal setupErrorRate;
        private LocalDate occurredAt;
        private String operatorId;
        private String remark;
    }

    @Data
    public static class Summary {
        private Long taskCount;
        private Long feedbackCount;
        private Long completedQuantity;
        private Long runEvaluableCount;
        private Long setupEvaluableCount;
        private BigDecimal predictedRunTotalMinutes;
        private BigDecimal actualRunTotalMinutes;
        private BigDecimal runBiasRate;
        private BigDecimal runMape;
        private BigDecimal predictedSetupMinutes;
        private BigDecimal actualSetupMinutes;
        private BigDecimal setupBiasRate;
        private BigDecimal setupMape;

        public static Summary empty() {
            Summary value = new Summary();
            value.setTaskCount(0L);
            value.setFeedbackCount(0L);
            value.setCompletedQuantity(0L);
            value.setRunEvaluableCount(0L);
            value.setSetupEvaluableCount(0L);
            value.setPredictedRunTotalMinutes(BigDecimal.ZERO);
            value.setActualRunTotalMinutes(BigDecimal.ZERO);
            value.setPredictedSetupMinutes(BigDecimal.ZERO);
            value.setActualSetupMinutes(BigDecimal.ZERO);
            return value;
        }
    }
}
