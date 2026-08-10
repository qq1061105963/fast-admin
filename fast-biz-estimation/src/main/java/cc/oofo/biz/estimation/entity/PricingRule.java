package cc.oofo.biz.estimation.entity;

import java.time.LocalDate;

import com.baomidou.mybatisplus.annotation.TableName;

import cc.oofo.framework.core.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_est_pricing_rule")
public class PricingRule extends BaseEntity<PricingRule> {
    private String code;
    private String name;
    private String ruleJson;
    private String roundingMode;
    private String version;
    private String status;
    private LocalDate effectiveFrom;
    private LocalDate effectiveTo;
}
