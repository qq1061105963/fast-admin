package cc.oofo.biz.meter.entity;

import com.baomidou.mybatisplus.annotation.TableName;

import cc.oofo.framework.core.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 器具项别(独立业务表,←老 dictionary ClassID17,按国标码)
 *
 * @author jlqj 重构
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_meter_category")
public class MeterCategory extends BaseEntity<MeterCategory> {

    /** 国标项别码(3位,= biz_meter.category_code) */
    private String code;

    /** 项别名称 */
    private String name;

    /** 排序 */
    private Integer sort;
}
