package cc.oofo.biz.confirm.entity.dto;

import java.util.Date;
import java.util.List;

import lombok.Data;

/**
 * 批量计量确认 DTO(对多条完检明细按同一结论确认)
 *
 * @author jlqj 重构
 */
@Data
public class ConfirmBatchDto {

    /** 委托明细ID列表 */
    private List<String> itemIds;

    /** 计量确认结论(dict:verify_conclusion;unqualified 将令器具停用) */
    private String confmConclusion;

    /** 证书有效期(可空) */
    private Date validDate;

    /** 证书编号(可空;批量时一般不统一填) */
    private String certiNo;

    /** 计量确认人(前端传当前用户) */
    private String confmMan;

}
