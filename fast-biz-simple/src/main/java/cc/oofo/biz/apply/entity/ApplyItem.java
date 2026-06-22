package cc.oofo.biz.apply.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;

import cc.oofo.framework.core.entity.BaseEntity;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

/**
 * 强检申请明细(由老 t_applies 迁移而来)
 *
 * @author jlqj 重构
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@TableName("biz_apply_item")
public class ApplyItem extends BaseEntity<ApplyItem> {

    /** 申请单(→biz_apply) */
    private String applyId;

    /** 器具(→biz_meter) */
    private String meterId;

    /** 审批状态(dict:apply_audit_status,审批维度) */
    private String auditStatus;

    /** 强检确认结果(dict:apply_strg_result,确认维度) */
    private String strgResult;

    /** 器具名称(列表展示,非持久;C7 明细 join) */
    @TableField(exist = false)
    private String meterName;

    /** 器具型号(列表展示,非持久) */
    @TableField(exist = false)
    private String meterModel;

    /** 器具出厂编号(列表展示,非持久) */
    @TableField(exist = false)
    private String meterFacCode;

}
