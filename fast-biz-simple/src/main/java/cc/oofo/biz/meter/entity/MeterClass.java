package cc.oofo.biz.meter.entity;

import com.baomidou.mybatisplus.annotation.TableName;

import cc.oofo.framework.core.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 器具种别(独立业务表,←老 dictionary ClassID18;category_code=种别码前3位=项别)
 *
 * @author jlqj 重构
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_meter_class")
public class MeterClass extends BaseEntity<MeterClass> {

    /** 国标种别码(6位,= biz_meter.class_code) */
    private String code;

    /** 种别名称 */
    private String name;

    /** 所属项别码(=种别码前3位) */
    private String categoryCode;

    /** 排序 */
    private Integer sort;
}
