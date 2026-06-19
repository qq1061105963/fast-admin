package cc.oofo.biz.delegate.entity.dto;

import java.util.List;

import lombok.Data;

/**
 * 委托单操作 DTO(受理/退回/收货核对共用)
 *
 * @author jlqj 重构
 */
@Data
public class DelegateActionDto {

    /** 选中的器具ID(→biz_meter);为空表示对该单全部明细操作 */
    private List<String> meterIds;

    /** 退回原因(refuse 用) */
    private String reason;

}
