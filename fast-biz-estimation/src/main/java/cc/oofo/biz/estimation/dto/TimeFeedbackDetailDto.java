package cc.oofo.biz.estimation.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class TimeFeedbackDetailDto {
    private List<Item> items;
    private Summary summary;

    @Data
    @Builder
    public static class Item {
        private String id;
        private String stepId;
        private Integer seqNo;
        private String processName;
        private Integer completedQuantity;
        private BigDecimal predictedRunMinutesPerPiece;
        private BigDecimal predictedRunTotalMinutes;
        private BigDecimal predictedSetupMinutes;
        private BigDecimal actualRunTotalMinutes;
        private BigDecimal actualSetupMinutes;
        private BigDecimal runErrorRate;
        private BigDecimal setupErrorRate;
        private LocalDate occurredAt;
        private String operatorId;
        private String remark;
    }

    @Data
    @Builder
    public static class Summary {
        private Integer stepCount;
        private Integer feedbackCount;
        private BigDecimal coverageRate;
        private BigDecimal predictedRunTotalMinutes;
        private BigDecimal actualRunTotalMinutes;
        private BigDecimal predictedSetupMinutes;
        private BigDecimal actualSetupMinutes;
        private BigDecimal runErrorRate;
        private BigDecimal setupErrorRate;
    }
}
