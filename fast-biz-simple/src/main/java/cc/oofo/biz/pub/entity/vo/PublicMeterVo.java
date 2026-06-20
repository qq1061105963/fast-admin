package cc.oofo.biz.pub.entity.vo;

import java.util.Date;

import lombok.Data;

/**
 * 公众查询-器具检定信息(脱敏:仅证明性字段,不含使用单位/联系人等隐私)
 *
 * @author jlqj 重构
 */
@Data
public class PublicMeterVo {

    /** 器具唯一码 */
    private String metCode;

    /** 器具名称 */
    private String name;

    /** 规格型号 */
    private String model;

    /** 制造厂商 */
    private String manufacturer;

    /** 证书编号 */
    private String certiNo;

    /** 检定结论(dict:verify_conclusion) */
    private String confmConclusion;

    /** 证书有效期 */
    private Date validDate;

}
