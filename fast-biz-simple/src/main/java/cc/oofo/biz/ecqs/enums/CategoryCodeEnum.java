package cc.oofo.biz.ecqs.enums;

/**
 * 器具专业 ↔ E-CQS 编码映射(§5.2,从老 cn.jiliangqiju.constant.CategoryCodeEnum 逐字照搬,原样保留)。
 * ecqsCode 是逗号分隔的 E-CQS 明细码集合,systemCode 是本系统器具专业码。
 *
 * @author jlqj 重构(原 yxuin)
 */
public enum CategoryCodeEnum {
    /** 力学 */
    MECHANICS("004,012,014,015,020,021,023,027,028,029,059,060,061,062,063,064,065,071", "3"),
    /** 电磁 */
    ELECTROMAGNETISM("038,066", "4"),
    /** 光学 */
    OPTICS("057,069", "5"),
    /** 化学 */
    CHEMISTRY("052,056,070", "7"),
    /** 声学 */
    ACOUSTICS("04,042", "8"),
    /** 电离辐射 */
    IONIZING_RADIATION("067,068", "9");

    final String ecqsCode;
    final String systemCode;

    CategoryCodeEnum(String ecqsCode, String systemCode) {
        this.ecqsCode = ecqsCode;
        this.systemCode = systemCode;
    }

    public String getEcqsCode() {
        return this.ecqsCode;
    }

    public String getSystemCode() {
        return this.systemCode;
    }

    /** 本系统专业码 → 代表性 E-CQS 码(取集合首个);找不到返回 null */
    public static String toEcqs(String systemCode) {
        for (CategoryCodeEnum e : values()) {
            if (e.systemCode.equals(systemCode)) {
                return e.ecqsCode.split(",")[0];
            }
        }
        return null;
    }

    /** E-CQS 明细码 → 本系统专业码;找不到返回 null */
    public static String toSystem(String ecqsCode) {
        if (ecqsCode == null) {
            return null;
        }
        for (CategoryCodeEnum e : values()) {
            for (String c : e.ecqsCode.split(",")) {
                if (c.equals(ecqsCode)) {
                    return e.systemCode;
                }
            }
        }
        return null;
    }
}
