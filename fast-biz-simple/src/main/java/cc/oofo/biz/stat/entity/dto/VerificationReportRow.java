package cc.oofo.biz.stat.entity.dto;

import java.util.Map;

import lombok.Data;

/**
 * 检定情况汇总报表行(对应老 statistic.getVerificationReport 的一行)。
 *
 * <p>按维度(辖区/单位/器具名称)聚合 biz_delegate_item 的已确认检定明细:
 * 件数、合格数/合格率、站内/站外检定数,以及按专业(辖区/单位)或用途(器具名称)的细分件数。
 *
 * @author jlqj 重构
 */
@Data
public class VerificationReportRow {

    /** 分组键(辖区:area_code;单位:org_id;器具名称:器具名) */
    private String key;

    /** 分组显示名(单位:单位名;辖区/器具名称:同 key) */
    private String name;

    /** 已确认检定件数(confm_conclusion 非空) */
    private long total;

    /** 合格件数(qualified/limited/permitted 计入合格) */
    private long qualified;

    /** 不合格件数(unqualified) */
    private long unqualified;

    /** 合格率(%,保留 2 位;total=0 时为 0) */
    private double qualificationRate;

    /** 站内检定件数(委托单 inspe_location='1') */
    private long innerVerify;

    /** 站外检定件数(委托单 inspe_location='3') */
    private long outerVerify;

    /** 细分件数:辖区/单位维度=专业码(meter_major)→件数;器具名称维度=用途码(meter_usage)→件数 */
    private Map<String, Long> breakdown;
}
