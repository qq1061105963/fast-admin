package cc.oofo.biz.apply.entity;

import java.util.Date;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;

import cc.oofo.framework.core.entity.BaseEntity;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

/**
 * 强检申请主表(由老 t_apply 迁移而来)
 *
 * @author jlqj 重构
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@TableName("biz_apply")
public class Apply extends BaseEntity<Apply> {

    /** 可读单号 A+yyMMdd+流水 */
    private String applyNo;

    /** 申请单位(→biz_org) */
    private String applyOrgId;

    /** 检定机构(→biz_org) */
    private String institId;

    /** 审核状态(dict:apply_audit_status) */
    private String auditStatus;

    /** 检定地点 */
    private String inspeLocation;

    /** 申请人 */
    private String applyPeo;

    /** 申请日期 */
    private Date applyDate;

    /** 机构受理人 */
    private String institPeo;

    /** 机构受理日期 */
    private Date institDate;

    /** 审核意见 */
    private String opinion;

    /** 备注 */
    private String remarks;

    /** 附件(老路径串,迁移后改挂 sys_file) */
    private String attachment;

    /** 发起人 */
    private String originator;

    /** 申请单位名称(列表展示,非持久) */
    @TableField(exist = false)
    private String applyOrgName;

    /** 检定机构名称(列表展示,非持久) */
    @TableField(exist = false)
    private String institName;

}
