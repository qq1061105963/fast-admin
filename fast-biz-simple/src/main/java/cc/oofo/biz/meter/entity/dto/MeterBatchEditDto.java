package cc.oofo.biz.meter.entity.dto;

import java.util.List;

import lombok.Data;

/**
 * 器具批量编辑 DTO(只改非空字段;批量统一设置选中器具的分类/用途等)
 *
 * @author jlqj 重构
 */
@Data
public class MeterBatchEditDto {

    /** 选中器具ID */
    private List<String> ids;

    /** 项别码(dict/biz_meter_category) */
    private String categoryCode;

    /** 种别码(dict/biz_meter_class) */
    private String classCode;

    /** 用途码 */
    private String usageCode;

    /** ABC 管理码(1/2/3) */
    private String abcCode;

    /** 强检判定(compulsory/non_compulsory/unconfirmed) */
    private String strgFlag;

}
