package cc.oofo.biz.stat.entity.dto;

import java.util.Date;

import lombok.Data;

/**
 * 检定台账行(对应老 statistic.countMeters 的一条明细,事实表 biz_delegate_item)。
 *
 * <p>列码(prof_code/usage_code/detail_status/confm_conclusion)由前端按字典翻译;
 * 导出走 {@link VerificationLedgerExportVo}(Service 预解析为中文)。
 *
 * @author jlqj 重构
 */
@Data
public class VerificationLedgerRow {

    /** 明细ID */
    private String id;

    /** 委托单号 */
    private String orderNo;

    /** 明细状态(dict:delegate_detail_status:returned/accepted/completed) */
    private String detailStatus;

    /** 使用单位名 */
    private String orgName;

    /** 使用单位辖区码 */
    private String areaCode;

    /** 器具名称 */
    private String meterName;

    /** 型号 */
    private String model;

    /** 测量范围 */
    private String meaRange;

    /** 准确度 */
    private String accuracy;

    /** 自编号 */
    private String devCode;

    /** 出厂编号 */
    private String facCode;

    /** 制造厂商 */
    private String facName;

    /** 专业码(dict:meter_major) */
    private String profCode;

    /** 用途码(dict:meter_usage) */
    private String usageCode;

    /** 检定机构名(器具 last_veri_org_id) */
    private String veriOrgName;

    /** 证书编号 */
    private String certiNo;

    /** 计量确认结论(dict:verify_conclusion) */
    private String confmConclusion;

    /** 检校完成日期 */
    private Date caliCpltDate;

    /** 证书有效期 */
    private Date validDate;

    /** 委托单受理时间 */
    private Date acceptTime;

    /** 委托单完成时间 */
    private Date cpltTime;
}
