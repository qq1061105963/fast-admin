package cc.oofo.biz.estimation.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import lombok.Data;

@Data
public class TimeFeedbackSaveDto {
    private List<Item> items;

    @Data
    public static class Item {
        private String stepId;
        private Integer completedQuantity;
        private BigDecimal actualRunTotalMinutes;
        private BigDecimal actualSetupMinutes;
        private LocalDate occurredAt;
        private String remark;
    }
}
