package cc.oofo.biz.estimation.dto;

import java.math.BigDecimal;

import lombok.Data;

@Data
public class QuoteStepDto {
    private String id;
    private Integer seqNo;
    private String processId;
    private String processName;
    private String machineClass;
    private String equipmentCode;
    private BigDecimal runMinutes;
    private BigDecimal setupMinutes;
    private BigDecimal materialCoefficient;
    private BigDecimal difficultyCoefficient;
    private BigDecimal adjustmentCoefficient;
    private String changeRuleCode;
    private BigDecimal runRate;
    private BigDecimal setupRate;
    private String changeReason;
}
