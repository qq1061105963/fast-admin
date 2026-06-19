package cc.oofo.biz.apply.entity.dto;

import lombok.Data;

/**
 * 强检确认 DTO(对明细确认强检/非强检)
 *
 * @author jlqj 重构
 */
@Data
public class ApplyConfirmDto {

    /** 申请明细ID(biz_apply_item) */
    private String itemId;

    /** 强检确认结果(dict:apply_strg_result) */
    private String strgResult;

}
