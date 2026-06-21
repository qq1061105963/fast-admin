package cc.oofo.biz.orgrelation.entity;

import com.baomidou.mybatisplus.annotation.TableName;

import cc.oofo.framework.core.entity.BaseEntity;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

/**
 * 机构审批关系(由老 t_orgrelation 迁移而来)。
 *
 * <p>使用单位({@code applyOrgId})↔ 审批/监管机构({@code institId})的多对多绑定,
 * 即"我的审批单位 / 我的检定机构"。
 *
 * @author jlqj 重构
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@TableName("biz_org_relation")
public class OrgRelation extends BaseEntity<OrgRelation> {

    /** 使用单位(→biz_org) */
    private String applyOrgId;

    /** 审批/监管机构(→biz_org) */
    private String institId;

    /** 关系类型(instit检定机构/govern监管单位/both二者) */
    private String relType;

    /** 备注 */
    private String remarks;

    /** 状态(1正常) */
    private Boolean status;
}
