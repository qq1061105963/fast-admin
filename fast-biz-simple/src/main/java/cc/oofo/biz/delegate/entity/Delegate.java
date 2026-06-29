package cc.oofo.biz.delegate.entity;

import java.util.Date;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;

import cc.oofo.framework.core.entity.BaseEntity;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

/**
 * 检定委托主表(由老 t_jdelegatemaster ⊕ t_delegatemaster 合并迁移而来)
 *
 * @author jlqj 重构
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@TableName("biz_delegate")
public class Delegate extends BaseEntity<Delegate> {

    /** 检定机构单号 */
    private String orderNo;

    /** 使用单位侧单号(ECQS回执) */
    private String dOrderNo;

    /** 委托单位(→biz_org) */
    private String clientOrgId;

    /** 检定单位(→biz_org) */
    private String veriOrgId;

    /** 付款单位(→biz_org) */
    private String paymentOrgId;

    /** 委托单状态(dict:delegate_status) */
    private String orderStatus;

    /** 送检方式(1送检2邮寄3现场) */
    private String inspeLocation;

    /** 送检日期 */
    private Date inspeDate;

    /** 受理时间 */
    private Date acceptTime;

    /** 派岗时间 */
    private Date sendTime;

    /** 完成时间 */
    private Date cpltTime;

    /** 数据来源 */
    private String whereFrom;

    /** 检定部门 */
    private String depNumber;

    /** 委托类型 */
    private String orderType;

    /** 检定类型 */
    private String checkType;

    /** 备注 */
    private String remarks;

    /** 退回原因 */
    private String refuseReason;

    // ===== 新增表单字段(完全复刻老 delegate_list.jsp,etl/79)=====
    /** 是否需要合同(1否2是) */
    private String needContract;
    /** 是否需要调修(1否2是) */
    private String needRepair;
    /** 证书提取方式(1自提2邮寄) */
    private String certiExtWay;
    /** 邮箱 */
    private String contactEmail;
    /** 联系人 */
    private String contactPerson;
    /** 预计送出时间 */
    private Date planSendTime;
    /** 是否出具结论(1否2是) */
    private String toGiveConclusion;
    /** 是否需要加快(1否2是) */
    private String isUrgent;
    /** 是否包装箱存放(1否2是) */
    private String isPackaged;
    /** 付款方式(1现金2转账) */
    private String paymentWay;
    /** 单位地址 */
    private String orgAddress;
    /** 联系电话 */
    private String contactPhone;
    /** 要求检出时间 */
    private Date reqCpltTime;
    /** 器具提取方式(1自提2邮寄) */
    private String meterExtWay;
    /** 邮编 */
    private String postCode;
    /** 手机号 */
    private String mobilePhone;
    /** 是否出具复校准/检测日期(1否2是) */
    private String toGiveValidate;

    /** 委托单位名称(列表展示,非持久) */
    @TableField(exist = false)
    private String clientOrgName;

    /** 检定单位名称(列表展示,非持久) */
    @TableField(exist = false)
    private String veriOrgName;

}
