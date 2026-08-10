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
@TableName("biz_est_quote_scheme")
public class QuoteScheme extends BaseEntity<QuoteScheme> {
    private String taskId;
    private String schemeType;
    private String sourcePartId;
    private String name;
    private String status;
    private BigDecimal totalRunMinutes;
    private BigDecimal totalSetupMinutes;
    private BigDecimal baseProcessAmount;
    private BigDecimal outsourcingAmount;
    private BigDecimal toolingAmount;
    private BigDecimal inspectionAmount;
    private BigDecimal processingAmount;
    private BigDecimal materialAmount;
    private BigDecimal otherAmount;
    private BigDecimal riskAmount;
    private BigDecimal managementAmount;
    private BigDecimal profitAmount;
    private BigDecimal unitUntaxedAmount;
    private BigDecimal untaxedAmount;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String ruleVersion;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String materialPriceVersion;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String pricingSnapshotJson;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String snapshotJson;
}
