package cc.oofo.biz.delegate.entity.dto;

import java.util.List;

import lombok.Data;

/**
 * 新建委托单 DTO(使用单位发起;完全复刻老 delegate_list.jsp 新建表单字段)
 *
 * @author jlqj 重构
 */
@Data
public class DelegateCreateDto {

    /** 委托单位(后端取当前登录机构,前端无需传) */
    private String clientOrgId;

    /** 检定机构(必填) */
    private String veriOrgId;

    /** 检定单位部门(→biz_dept) */
    private String depNumber;

    /** 委托单类型(1逾期未检2即将到期) */
    private String orderType;

    /** 送检类型(1检定2校准3检测) */
    private String checkType;

    /** 送检方式(1自送检2邮寄送检3到现场检) */
    private String inspeLocation;

    /** 是否需要合同(1否2是) */
    private String needContract;

    /** 是否需要调修(1否2是) */
    private String needRepair;

    /** 证书提取方式(1自提2邮寄) */
    private String certiExtWay;

    /** 器具提取方式(1自提2邮寄) */
    private String meterExtWay;

    /** 是否需要加快(1否2是) */
    private String isUrgent;

    /** 是否包装箱存放(1否2是) */
    private String isPackaged;

    /** 是否出具结论(1否2是) */
    private String toGiveConclusion;

    /** 是否出具复校准/检测日期(1否2是) */
    private String toGiveValidate;

    /** 付款方式(1现金2银行转账) */
    private String paymentWay;

    /** 邮箱(必填) */
    private String contactEmail;

    /** 联系人(必填) */
    private String contactPerson;

    /** 单位地址(必填) */
    private String orgAddress;

    /** 联系电话(必填) */
    private String contactPhone;

    /** 手机号(必填) */
    private String mobilePhone;

    /** 邮编 */
    private String postCode;

    /** 预计送出时间(yyyy-MM-dd) */
    private String planSendTime;

    /** 要求检出时间(yyyy-MM-dd) */
    private String reqCpltTime;

    /** 备注 */
    private String remarks;

    /** 委托器具ID列表(必填) */
    private List<String> meterIds;

}
