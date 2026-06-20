package cc.oofo.biz.apply.entity.dto;

import lombok.Data;

/**
 * 强检申请审核 DTO(单步:通过/驳回)
 *
 * @author jlqj 重构
 */
@Data
public class ApplyAuditDto {

    /** 申请单ID */
    private String id;

    /** 审核结果(dict:apply_audit_status):passed 审核通过 / rejected_or_cancelled 撤销·未通过 */
    private String auditStatus;

    /** 机构受理人 */
    private String institPeo;

    /** 审核意见 */
    private String opinion;

}
