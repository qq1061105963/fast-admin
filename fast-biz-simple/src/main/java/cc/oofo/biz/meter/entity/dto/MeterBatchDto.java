package cc.oofo.biz.meter.entity.dto;

import java.util.List;

import lombok.Data;

/**
 * 器具批量操作 DTO
 *
 * @author jlqj 重构
 */
@Data
public class MeterBatchDto {

    /** 选中的器具ID列表 */
    private List<String> ids;

    /** 目标流转状态(dict:meter_flow_status;批量改状态时用) */
    private String transStatus;

}
