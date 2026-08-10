package cc.oofo.biz.estimation.entity;

import java.math.BigDecimal;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;

import cc.oofo.framework.core.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_est_quote_step")
public class QuoteStep extends BaseEntity<QuoteStep> {
    private String schemeId;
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
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal runRate;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal setupRate;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String rateVersion;
    private BigDecimal runCost;
    private BigDecimal setupCost;
    private BigDecimal amount;
    private String sourceType;
    private String sourceRefId;
    private String changeReason;
    private BigDecimal confidence;
}
