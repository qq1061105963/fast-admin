package cc.oofo.biz.org.entity.dto;

import lombok.Data;

/**
 * 机构注册审核 DTO(单步审核:通过/驳回)
 *
 * @author jlqj 重构
 */
@Data
public class OrgAuditDto {

    /** 机构ID */
    private String id;

    /** 审核结果(dict:org_audit_status):approved 通过 / rejected 驳回 */
    private String auditStatus;

    /** 审核人(前端传当前用户名) */
    private String auditPerson;

}
