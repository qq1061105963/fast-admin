package cc.oofo.biz.orgrelation.entity.vo;

import lombok.Data;

/**
 * "我的审批单位/检定机构"列表行(biz_org_relation join biz_org)。
 *
 * @author jlqj 重构
 */
@Data
public class OrgRelationVo {

    /** 关系ID(解绑用) */
    private String id;

    /** 审批/监管机构ID */
    private String institId;

    /** 机构名称 */
    private String orgName;

    /** 统一社会信用代码 */
    private String orgCode;

    /** 行政区域 */
    private String areaCode;

    /** 关系类型(instit/govern/both) */
    private String relType;

    /** 备注 */
    private String remarks;
}
