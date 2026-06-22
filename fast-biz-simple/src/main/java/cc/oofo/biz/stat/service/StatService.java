package cc.oofo.biz.stat.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.SimpleDateFormat;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import cc.oofo.biz.apply.entity.Apply;
import cc.oofo.biz.apply.mapper.ApplyMapper;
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

    /** 报表/台账 缓存 TTL(秒):统计容忍分钟级延迟,数据变更不主动失效,靠 TTL 自然过期 */
    private static final long REPORT_TTL_SEC = 300;
    private static final long LEDGER_COUNT_TTL_SEC = 120;

    private final OrgMapper orgMapper;
    private final MeterMapper meterMapper;
    private final DelegateMapper delegateMapper;
    private final ApplyMapper applyMapper;
    private final StatMapper statMapper;
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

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
        // 证书表无 org_id 且未登记 F1,certMapper.selectCount 会返回全量;改按当前数据范围 join meter 统计
        d.setCertTotal(statMapper.countCertInScope(DataScopeContextHolder.get()));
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

        String cacheKey = "stat:report:" + dim + ":" + nz(startDate) + ":" + nz(endDate) + ":" + scopeKey(scope);
        List<VerificationReportRow> cached = readReportCache(cacheKey);
        if (cached != null) {
            return cached;
        }
        List<VerificationReportRow> rows = computeReport(dim, startDate, endDate, scope);
        writeReportCache(cacheKey, rows);
        return rows;
    }

    /** 纯计算(不读写缓存):合并查询 → 按维度键聚合标量行 + breakdown + 合格率 + 按件数倒序 */
    private List<VerificationReportRow> computeReport(String dim, String startDate, String endDate,
            DataScopeContext scope) {
        List<VerificationReportRow> rows = new ArrayList<>();
        // 嵌套查询已在 DB 端按维度键(派生表 unicode_ci collation)精确聚合,每行=一个维度组,无需 Java 二次聚合
        for (Map<String, Object> r : statMapper.selectReportMerged(dim, startDate, endDate, scope)) {
            VerificationReportRow row = new VerificationReportRow();
            row.setKey(str(r.get("rk")));
            row.setName(str(r.get("rn")));
            row.setTotal(num(r.get("total")));
            row.setQualified(num(r.get("qualified")));
            row.setUnqualified(num(r.get("unqualified")));
            row.setInnerVerify(num(r.get("inner_verify")));
            row.setOuterVerify(num(r.get("outer_verify")));
            row.setBreakdown(parseBreakdown(r.get("breakdown")));
            if (row.getTotal() > 0) {
                double rate = BigDecimal.valueOf(row.getQualified() * 100.0 / row.getTotal())
                        .setScale(2, RoundingMode.HALF_UP).doubleValue();
                row.setQualificationRate(rate);
            }
            rows.add(row);
        }
        rows.sort((a, b) -> Long.compare(b.getTotal(), a.getTotal()));
        return rows;
    }

    /** 解析 GROUP_CONCAT 的 breakdown 串("code:cnt,code:cnt,...")→ {code: cnt} */
    private static Map<String, Long> parseBreakdown(Object concat) {
        Map<String, Long> m = new LinkedHashMap<>();
        if (concat == null) {
            return m;
        }
        for (String pair : concat.toString().split(",")) {
            int i = pair.lastIndexOf(':');
            if (i > 0) {
                try {
                    m.put(pair.substring(0, i), Long.parseLong(pair.substring(i + 1)));
                } catch (NumberFormatException ignore) {
                    // 跳过异常项
                }
            }
        }
        return m;
    }

    /**
     * 预热:强制重算全量(scope=ALL)某维度报表并刷新缓存(供定时任务)。
     * 使超管/全量请求前台永远命中预热缓存(秒级),避开 ~5s 冷聚合。
     */
    public void refreshFullReport(String dimension) {
        String dim = DIMENSIONS.contains(dimension) ? dimension : "district";
        String cacheKey = "stat:report:" + dim + ":" + nz(null) + ":" + nz(null) + ":" + scopeKey(null);
        writeReportCache(cacheKey, computeReport(dim, null, null, null));
    }

    private static long num(Object o) {
        return o == null ? 0L : ((Number) o).longValue();
    }

    /**
     * 检定台账分页(对应老 statistic.countMeters)。数据范围手动下传。
     *
     * @param type 明细状态(returned/accepted/completed),空=全部
     */
    public IPage<VerificationLedgerRow> ledgerPage(String type, String profCode, String usageCode,
            String area, String startDate, String endDate, long page, long pageSize) {
        DataScopeContext scope = DataScopeContextHolder.get();
        // 总数:独立 count + 缓存(避免翻页重复 ~5s 大表 count);再 setSearchCount(false) 跳过 MP 自动 count,
        // 使数据查询能走 FORCE INDEX(全量+type 时 4.8s→0.07s)而不被 MP count 改写干扰。
        String countKey = "stat:ledger:count:" + nz(type) + ":" + nz(profCode) + ":" + nz(usageCode)
                + ":" + nz(area) + ":" + nz(startDate) + ":" + nz(endDate) + ":" + scopeKey(scope);
        Long total = readCount(countKey);
        if (total == null) {
            total = statMapper.selectLedgerCount(type, profCode, usageCode, area, startDate, endDate, scope);
            writeCount(countKey, total);
        }
        Page<VerificationLedgerRow> p = new Page<>(page, pageSize);
        p.setSearchCount(false);
        p.setTotal(total);
        statMapper.selectLedgerPage(p, type, profCode, usageCode, area, startDate, endDate, scope);
        return p;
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

    // ==================== 缓存 helper(失败一律退回实时计算,不影响主流程) ====================

    private List<VerificationReportRow> readReportCache(String key) {
        try {
            String json = redis.opsForValue().get(key);
            if (json != null) {
                return objectMapper.readValue(json, new TypeReference<List<VerificationReportRow>>() {});
            }
        } catch (Exception ignore) {
            // 读缓存失败 → 退回实时计算
        }
        return null;
    }

    private void writeReportCache(String key, List<VerificationReportRow> rows) {
        try {
            redis.opsForValue().set(key, objectMapper.writeValueAsString(rows), Duration.ofSeconds(REPORT_TTL_SEC));
        } catch (Exception ignore) {
            // 写缓存失败 → 忽略
        }
    }

    private Long readCount(String key) {
        try {
            String v = redis.opsForValue().get(key);
            return v == null ? null : Long.valueOf(v);
        } catch (Exception ignore) {
            return null;
        }
    }

    private void writeCount(String key, long total) {
        try {
            redis.opsForValue().set(key, String.valueOf(total), Duration.ofSeconds(LEDGER_COUNT_TTL_SEC));
        } catch (Exception ignore) {
            // 忽略
        }
    }

    /** 数据范围指纹(进缓存 key:不同范围结果不同) */
    private static String scopeKey(DataScopeContext s) {
        if (s == null || !s.isRestricted()) {
            return "all";
        }
        if (s.getScopeType() == DataScopeContext.AREA) {
            return "area:" + (s.getAreaPrefix() == null ? "none" : s.getAreaPrefix());
        }
        Set<String> ids = s.getOrgIds();
        if (ids == null || ids.isEmpty()) {
            return "none";
        }
        return "org:" + ids.stream().sorted().collect(Collectors.joining(",")).hashCode();
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

}
