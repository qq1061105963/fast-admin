package cc.oofo.biz.delegate.entity.dto;

import java.util.List;

import lombok.Data;

/**
 * 新建委托单 DTO(使用单位发起)
 *
 * @author jlqj 重构
 */
@Data
public class DelegateCreateDto {

    /** 委托单位(使用单位 biz_org.id;前端传当前机构) */
    private String clientOrgId;

    /** 检定机构(biz_org.id;前端选择) */
    private String veriOrgId;

    /** 检校类型 */
    private String checkType;

    /** 检定地点 */
    private String inspeLocation;

    /** 备注 */
    private String remarks;

    /** 委托器具ID列表(biz_meter.id) */
    private List<String> meterIds;

}
