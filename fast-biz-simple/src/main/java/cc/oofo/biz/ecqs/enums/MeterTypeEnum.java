package cc.oofo.biz.ecqs.enums;

/**
 * 强检计量器具类型 ↔ E-CQS(§5.2,从老 cn.jiliangqiju.constant.MeterTypeEnum 逐字照搬,原样保留)。
 * 1 社会公用计量标准 / 2 部门和企事业单位最高计量标准 / 3 工作计量器具。
 * ⚠️ 字段值逐字保留老定义(不"纠正"看似反向的 ecqsCode/systemCode,梳理 §6.10 已记命名脏)。
 *
 * @author jlqj 重构(原 yxuin)
 */
public enum MeterTypeEnum {
    /** 社会公用计量标准 */
    SOCIETY("1", "11"),
    /** 部门和企事业单位最高计量标准 */
    DEPARTMENT("2", "12"),
    /** 工作计量器具 */
    WORK("3", "");

    final String ecqsCode;
    final String systemCode;

    MeterTypeEnum(String ecqsCode, String systemCode) {
        this.ecqsCode = ecqsCode;
        this.systemCode = systemCode;
    }

    public String getEcqsCode() {
        return this.ecqsCode;
    }

    public String getSystemCode() {
        return this.systemCode;
    }
}
