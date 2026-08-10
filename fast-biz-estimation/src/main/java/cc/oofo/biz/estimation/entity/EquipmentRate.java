package cc.oofo.biz.estimation.entity;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.baomidou.mybatisplus.annotation.TableName;

import cc.oofo.framework.core.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_est_equipment_rate")
public class EquipmentRate extends BaseEntity<EquipmentRate> {
    private String equipmentCode;
    private String equipmentName;
    private String machineClass;
    private BigDecimal runRate;
    private BigDecimal setupRate;
    private LocalDate effectiveFrom;
    private LocalDate effectiveTo;
    private String version;
    private String status;
}
