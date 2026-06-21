package cc.oofo.biz.delegate.entity.dto;

import lombok.Data;

/**
 * 委托单编辑 DTO(仅 created 状态可改 header)
 *
 * @author jlqj 重构
 */
@Data
public class DelegateUpdateDto {

    /** 委托单ID */
    private String id;

    /** 检定单位(→biz_org) */
    private String veriOrgId;

    /** 检校类型(检定/校准…) */
    private String checkType;

    /** 检定地点 */
    private String inspeLocation;

    /** 备注 */
    private String remarks;

}
