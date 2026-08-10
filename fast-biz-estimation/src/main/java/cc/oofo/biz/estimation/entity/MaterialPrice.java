package cc.oofo.biz.estimation.entity;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.baomidou.mybatisplus.annotation.TableName;

import cc.oofo.framework.core.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_est_material_price")
public class MaterialPrice extends BaseEntity<MaterialPrice> {
    private String materialCode;
    private String materialName;
    private String materialState;
    private String specification;
    private String unit;
    private BigDecimal density;
    private BigDecimal untaxedPrice;
    private String supplier;
    private LocalDate effectiveFrom;
    private LocalDate effectiveTo;
    private String version;
    private String status;
}
