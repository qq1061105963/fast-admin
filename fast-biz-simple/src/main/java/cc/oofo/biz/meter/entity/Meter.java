package cc.oofo.biz.meter.entity;

import java.util.Date;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;

import cc.oofo.framework.core.entity.BaseEntity;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

/**
 * 计量器具台账(由老 t_meters 迁移而来)
 *
 * @author jlqj 重构
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@TableName("biz_meter")
public class Meter extends BaseEntity<Meter> {

    /** 所属单位ID(→biz_org) */
    private String orgId;

    /** 计量器具编码(E-CQS赋码) */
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

    /** 生产单位社会信用代码 */
    private String facOrgCode;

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

    /** 生产属地(dict:production_locale) */
    private String prodPlace;

    /** 能源计量使用场合(dict:energy_meter_scene) */
    private String energyScene;

    /** 流转状态(dict:meter_flow_status) */
    private String transStatus;

    /** 器具自身是否强检(←IsStrgVeri) */
    private Boolean isCompulsoryMeter;

    /** 检定机构强检判定(dict:meter_strg_flag) */
    private String strgFlag;

    /** 是否被委托单引用 */
    private Boolean quote;

    /** 检定机构(→biz_org) */
    private String veriOrgId;

    /** 上次检定机构(→biz_org) */
    private String lastVeriOrgId;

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

    /** E-CQS赋码状态 */
    private Long codeStatus;

    /** 赋码错误标记 */
    private String codeError;

    /** 管理部门 */
    private String manageDept;

    /** 使用部门 */
    private String useDept;

    /** 持有人 */
    private String owner;

    /** 持有人电话 */
    private String ownerPhone;

    /** 申请人 */
    private String applicant;

    /** 申请日期 */
    private Date appliDate;

    /** 审核日期 */
    private Date apprDate;

    /** 数据来源 */
    private String whereFrom;

    /** 所属单位名称(列表展示,非持久) */
    @TableField(exist = false)
    private String orgName;

    /** 检定机构名称(列表展示,非持久) */
    @TableField(exist = false)
    private String veriOrgName;

}
