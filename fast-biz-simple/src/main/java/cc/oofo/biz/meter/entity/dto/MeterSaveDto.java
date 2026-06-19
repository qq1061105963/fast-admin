package cc.oofo.biz.meter.entity.dto;

import java.util.Date;

import com.fasterxml.jackson.annotation.JsonInclude;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 器具台账保存DTO
 *
 * @author jlqj 重构
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class MeterSaveDto {

    /** 主键ID(编辑时传入) */
    private String id;

    /** 所属单位ID */
    private String orgId;

    /** 计量器具编码 */
    private String metCode;

    /** 设备编号 */
    private String devCode;

    /** 出厂编号 */
    private String facCode;

    /** 器具名称 */
    private String name;

    /** 型号 */
    private String model;

    /** 测量范围 */
    private String meaRange;

    /** 准确度 */
    private String accuracy;

    /** 生产单位 */
    private String facName;

    /** 器具项别(dict:meter_category) */
    private String categoryCode;

    /** 器具种别(dict:meter_class) */
    private String classCode;

    /** ABC管理码(dict:abc_manage_code) */
    private String abcCode;

    /** 器具专业(dict:meter_major) */
    private String profCode;

    /** 器具用途(dict:meter_usage) */
    private String usageCode;

    /** 流转状态(dict:meter_flow_status) */
    private String transStatus;

    /** 器具自身是否强检 */
    private Boolean isCompulsoryMeter;

    /** 检定机构强检判定(dict:meter_strg_flag) */
    private String strgFlag;

    /** 检定机构(→biz_org) */
    private String veriOrgId;

    /** 有效期 */
    private Date validDate;

    /** 检定周期(月) */
    private Integer veriMonths;

    /** 溯源方式(dict:trace_method) */
    private String tracedWay;

    /** 计量确认结论(dict:verify_conclusion) */
    private String confmConclusion;

    /** 证书编号 */
    private String certiNo;

    /** 管理部门 */
    private String manageDept;

    /** 使用部门 */
    private String useDept;

    /** 持有人 */
    private String owner;

    /** 持有人电话 */
    private String ownerPhone;

}
