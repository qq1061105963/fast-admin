package cc.oofo.biz.estimation.dto;

import java.math.BigDecimal;

import lombok.Data;

@Data
public class SchemeCostsDto {
    private BigDecimal outsourcingAmount;
    private BigDecimal toolingAmount;
    private BigDecimal inspectionAmount;
    private BigDecimal otherAmount;
}
