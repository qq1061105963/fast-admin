package cc.oofo.biz.stat.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;

import cc.oofo.biz.apply.entity.Apply;
import cc.oofo.biz.apply.mapper.ApplyMapper;
import cc.oofo.biz.cert.mapper.MeterCertificateMapper;
import cc.oofo.biz.delegate.entity.Delegate;
import cc.oofo.biz.delegate.mapper.DelegateMapper;
import cc.oofo.biz.meter.entity.Meter;
import cc.oofo.biz.meter.mapper.MeterMapper;
import cc.oofo.biz.org.mapper.OrgMapper;
import cc.oofo.biz.stat.entity.dto.StatOverviewDto;
import cc.oofo.biz.stat.entity.dto.VerificationReportRow;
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

    private static String str(Object o) {
        return o == null ? null : o.toString();
    }

}
