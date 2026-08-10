package cc.oofo.biz.estimation.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import lombok.Data;

@Data
public class QuoteCreateDto {
    private String customerName;
    private String projectName;
    private String partNo;
    private String drawingRevision;
    private String partName;
    private Integer quantity;
    private String quoteType;
    private LocalDate quoteDate;
    private LocalDate expectedDeliveryDate;
    private BigDecimal materialCost;
    private BigDecimal blankWeightKg;
    private BigDecimal materialLossCoefficient;
    private String remark;
}
