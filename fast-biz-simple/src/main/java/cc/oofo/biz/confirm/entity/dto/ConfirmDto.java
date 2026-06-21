package cc.oofo.biz.confirm.entity.dto;

import java.util.Date;

import lombok.Data;

/**
 * 计量确认 DTO(使用单位对完检明细做计量确认)
 *
 * @author jlqj 重构
 */
@Data
public class ConfirmDto {

    /** 委托明细ID(biz_delegate_item) */
    private String itemId;

    /** 计量确认结论(dict:verify_conclusion;unqualified 将令器具停用) */
    private String confmConclusion;

    /** 证书有效期 */
    private Date validDate;

    /** 证书编号 */
    private String certiNo;

    /** 计量确认人(前端传当前用户) */
    private String confmMan;

}
