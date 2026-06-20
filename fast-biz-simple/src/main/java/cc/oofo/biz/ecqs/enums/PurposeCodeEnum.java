package cc.oofo.biz.ecqs.enums;

/**
 * 工作计量器具用途 ↔ E-CQS(§5.2,从老 cn.jiliangqiju.constant.PurposeCodeEnum 逐字照搬,原样保留)。
 * 1 安全防护 / 2 医疗卫生 / 3 环境监测 / 4 贸易结算。
 *
 * @author jlqj 重构(原 yxuin)
 */
public enum PurposeCodeEnum {
    /** 安全防护 */
    Safety("1", "32", "安全防护"),
    /** 医疗卫生 */
    Medical_Treatment("2", "33", "医疗卫生"),
    /** 环境监测 */
    Monitoring("3", "34", "环境监测"),
    /** 贸易结算(原文 name 即"安全贸易结算防护",照搬) */
    Trade("4", "31", "安全贸易结算防护");

    final String ecqsCode;
    final String systemCode;
    final String name;

    PurposeCodeEnum(String ecqsCode, String systemCode, String name) {
        this.ecqsCode = ecqsCode;
        this.systemCode = systemCode;
        this.name = name;
    }

    public String getName() {
        return this.name;
    }

    public String getEcqsCode() {
        return this.ecqsCode;
    }

    public String getSystemCode() {
        return this.systemCode;
    }
}
