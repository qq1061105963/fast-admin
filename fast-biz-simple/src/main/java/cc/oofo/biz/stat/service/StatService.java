package cc.oofo.biz.stat.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import cc.oofo.biz.apply.entity.Apply;
import cc.oofo.biz.apply.mapper.ApplyMapper;
import cc.oofo.biz.cert.mapper.MeterCertificateMapper;
import cc.oofo.biz.delegate.entity.Delegate;
import cc.oofo.biz.delegate.mapper.DelegateMapper;
import cc.oofo.biz.meter.entity.Meter;
import cc.oofo.biz.meter.mapper.MeterMapper;
import cc.oofo.biz.org.mapper.OrgMapper;
import cc.oofo.biz.stat.entity.dto.StatOverviewDto;
import cc.oofo.biz.stat.entity.dto.VerificationLedgerRow;
import cc.oofo.biz.stat.entity.dto.VerificationReportRow;
import cc.oofo.biz.stat.entity.vo.VerificationLedgerExportVo;
import cc.oofo.biz.stat.mapper.StatMapper;
import cc.oofo.utils.context.DataScopeContext;
import cc.oofo.utils.context.DataScopeContextHolder;
import lombok.RequiredArgsConstructor;

/**
 * 统计 Service(首页概览:复用各模块 mapper 的 selectCount)
 *
 * @author jlqj 重构
 */
@Service
@RequiredArgsConstructor
public class StatService {

    private static final Set<String> DIMENSIONS = Set.of("district", "organization", "meter_name");

    /** 计量确认结论 码→名(导出翻译) */
    private static final Map<String, String> CONFM_LABEL = Map.of(
            "qualified", "合格", "limited", "限用", "permitted", "准用", "unqualified", "不合格");
    /** 明细状态 码→名(导出翻译) */
    private static final Map<String, String> DETAIL_STATUS_LABEL = Map.of(
            "returned", "已退回", "accepted", "已受理", "completed", "已检校完成");

    private final OrgMapper orgMapper;
    private final MeterMapper meterMapper;
    private final DelegateMapper delegateMapper;
    private final ApplyMapper applyMapper;
    private final MeterCertificateMapper certMapper;
    private final StatMapper statMapper;

    public StatOverviewDto overview() {
        StatOverviewDto d = new StatOverviewDto();
        d.setOrgTotal(orgMapper.selectCount(null));
        d.setMeterTotal(meterMapper.selectCount(null));
        d.setMeterInUse(meterMapper.selectCount(new QueryWrapper<Meter>().eq("trans_status", "in_use")));
        d.setDelegateTotal(delegateMapper.selectCount(null));
        d.setDelegateCompleted(
                delegateMapper.selectCount(new QueryWrapper<Delegate>().eq("order_status", "completed")));
        d.setApplyTotal(applyMapper.selectCount(null));
        d.setApplyPending(applyMapper.selectCount(new QueryWrapper<Apply>().eq("audit_status", "pending")));
        d.setCertTotal(certMapper.selectCount(null));
        return d;
    }

    /**
     * 检定情况汇总报表(对应老 statistic.getVerificationReport)。
     *
     * <p>按维度聚合已确认检定明细,回填每行的专业/用途细分件数并计算合格率。
     * 数据范围读当前请求 {@link DataScopeContext} 手动下传(StatMapper 不走 F1 自动拦截)。
     *
     * @param dimension district(辖区) | organization(单位) | meter_name(器具名称),非法值按 district 处理
     * @param startDate 检校完成日期下界(yyyy-MM-dd,可空)
     * @param endDate   检校完成日期上界(yyyy-MM-dd,可空)
     */
    public List<VerificationReportRow> verificationReport(String dimension, String startDate, String endDate) {
        String dim = DIMENSIONS.contains(dimension) ? dimension : "district";
        DataScopeContext scope = DataScopeContextHolder.get();

        List<VerificationReportRow> rows = statMapper.verificationReport(dim, startDate, endDate, scope);

        // 细分件数(专业/用途)按维度键归并到各行
        Map<String, Map<String, Long>> breakdownByKey = new LinkedHashMap<>();
        for (Map<String, Object> r : statMapper.verificationBreakdown(dim, startDate, endDate, scope)) {
            String key = str(r.get("rk"));
            String code = str(r.get("code"));
            if (code == null || code.isEmpty()) {
                code = "unknown";
            }
            long cnt = ((Number) r.get("cnt")).longValue();
            breakdownByKey.computeIfAbsent(key, k -> new LinkedHashMap<>()).put(code, cnt);
        }

        for (VerificationReportRow row : rows) {
            row.setBreakdown(breakdownByKey.getOrDefault(row.getKey(), Map.of()));
            if (row.getTotal() > 0) {
                double rate = BigDecimal.valueOf(row.getQualified() * 100.0 / row.getTotal())
                        .setScale(2, RoundingMode.HALF_UP).doubleValue();
                row.setQualificationRate(rate);
            }
        }
        return rows;
    }

    /**
     * 检定台账分页(对应老 statistic.countMeters)。数据范围手动下传。
     *
     * @param type 明细状态(returned/accepted/completed),空=全部
     */
    public IPage<VerificationLedgerRow> ledgerPage(String type, String profCode, String usageCode,
            String area, String startDate, String endDate, long page, long pageSize) {
        DataScopeContext scope = DataScopeContextHolder.get();
        Page<VerificationLedgerRow> p = new Page<>(page, pageSize);
        return statMapper.selectLedgerPage(p, type, profCode, usageCode, area, startDate, endDate, scope);
    }

    /** 检定台账导出(同筛选;展示值预解析为中文)。 */
    public List<VerificationLedgerExportVo> ledgerExport(String type, String profCode, String usageCode,
            String area, String startDate, String endDate) {
        DataScopeContext scope = DataScopeContextHolder.get();
        List<VerificationLedgerRow> rows =
                statMapper.selectLedgerList(type, profCode, usageCode, area, startDate, endDate, scope);
        Map<String, String> profMap = dictMap("meter_major");
        Map<String, String> usageMap = dictMap("meter_usage");
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd");
        return rows.stream().map(r -> {
            VerificationLedgerExportVo v = new VerificationLedgerExportVo();
            v.setOrderNo(r.getOrderNo());
            v.setOrgName(r.getOrgName());
            v.setMeterName(r.getMeterName());
            v.setModel(r.getModel());
            v.setMeaRange(r.getMeaRange());
            v.setAccuracy(r.getAccuracy());
            v.setDevCode(r.getDevCode());
            v.setFacCode(r.getFacCode());
            v.setProfName(label(profMap, r.getProfCode()));
            v.setUsageName(label(usageMap, r.getUsageCode()));
            v.setVeriOrgName(r.getVeriOrgName());
            v.setCertiNo(r.getCertiNo());
            v.setConfmLabel(CONFM_LABEL.getOrDefault(r.getConfmConclusion(), r.getConfmConclusion()));
            v.setStatusLabel(DETAIL_STATUS_LABEL.getOrDefault(r.getDetailStatus(), r.getDetailStatus()));
            v.setCaliCpltDate(fmtDate(fmt, r.getCaliCpltDate()));
            v.setValidDate(fmtDate(fmt, r.getValidDate()));
            return v;
        }).toList();
    }

    /** 字典 码→名 */
    private Map<String, String> dictMap(String type) {
        Map<String, String> m = new HashMap<>();
        for (Map<String, Object> d : statMapper.selectDict(type)) {
            m.put(str(d.get("v")), str(d.get("l")));
        }
        return m;
    }

    private static String label(Map<String, String> dict, String code) {
        return code == null ? null : dict.getOrDefault(code, code);
    }

    private static String fmtDate(SimpleDateFormat fmt, Date d) {
        return d == null ? null : fmt.format(d);
    }

    private static String str(Object o) {
        return o == null ? null : o.toString();
    }

}
