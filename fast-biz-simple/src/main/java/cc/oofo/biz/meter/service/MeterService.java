package cc.oofo.biz.meter.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import cc.oofo.biz.meter.entity.Meter;
import cc.oofo.biz.meter.entity.MeterCategory;
import cc.oofo.biz.meter.entity.MeterClass;
import cc.oofo.biz.meter.entity.dto.MeterSaveDto;
import cc.oofo.biz.meter.entity.query.MeterQuery;
import cc.oofo.biz.meter.entity.vo.MeterExportVo;
import cc.oofo.biz.meter.entity.vo.MeterImportVo;
import cc.oofo.biz.meter.entity.vo.MeterPrintVo;
import cc.oofo.biz.meter.mapper.MeterCategoryMapper;
import cc.oofo.biz.meter.mapper.MeterClassMapper;
import cc.oofo.biz.meter.mapper.MeterMapper;
import cc.oofo.biz.org.service.OrgNameResolver;
import cc.oofo.framework.core.service.BaseService;
import cc.oofo.utils.context.AuditContextHolder;
import cc.oofo.framework.excel.ExcelUtil;
import cc.oofo.framework.excel.ImportResult;
import cc.oofo.framework.exception.BizException;
import lombok.RequiredArgsConstructor;

/**
 * 器具台账 Service
 *
 * @author jlqj 重构
 */
@Service
@Transactional
@RequiredArgsConstructor
public class MeterService extends BaseService<Meter> {

    private final MeterCategoryMapper categoryMapper;
    private final MeterClassMapper classMapper;
    private final MeterMapper meterMapper;
    private final OrgNameResolver orgNameResolver;

    /** 流转状态/强检判定/ABC 展示值映射(与前端一致) */
    private static final Map<String, String> STATUS_LABEL = Map.ofEntries(
            Map.entry("in_use", "在用"), Map.entry("pending_accept", "待验收"),
            Map.entry("stored", "已入库"), Map.entry("issued", "已领出"),
            Map.entry("repairing", "维修中"), Map.entry("stopped", "停用"),
            Map.entry("disabled", "禁用"), Map.entry("sealed", "封存"),
            Map.entry("scrapped", "已报废"), Map.entry("removed", "已删除"));
    private static final Map<String, String> STRG_LABEL = Map.of(
            "compulsory", "强检", "unconfirmed", "未确认", "non_compulsory", "非强检");
    private static final Map<String, String> ABC_LABEL = Map.of("1", "A", "2", "B", "3", "C");

    public Page<Meter> page(MeterQuery query) {
        Page<Meter> p = page(query.getMPPage(), query.getQueryWrapper());
        enrichOrgNames(p.getRecords());
        return p;
    }

    /** 列表 join 机构名(所属单位 / 检定机构) */
    private void enrichOrgNames(List<Meter> records) {
        if (records == null || records.isEmpty()) {
            return;
        }
        List<String> ids = new ArrayList<>();
        records.forEach(m -> {
            ids.add(m.getOrgId());
            ids.add(m.getVeriOrgId());
        });
        Map<String, String> names = orgNameResolver.namesByIds(ids);
        records.forEach(m -> {
            m.setOrgName(names.get(m.getOrgId()));
            m.setVeriOrgName(names.get(m.getVeriOrgId()));
        });
    }

    public Meter detail(String id) {
        Meter meter = getById(id);
        if (meter == null) {
            throw new BizException("器具不存在");
        }
        return meter;
    }

    public String add(MeterSaveDto dto) {
        Meter entity = new Meter();
        BeanUtils.copyProperties(dto, entity);
        if (entity.getTransStatus() == null) {
            entity.setTransStatus("pending_accept");
        }
        if (entity.getStrgFlag() == null) {
            entity.setStrgFlag("unconfirmed");
        }
        save(entity);
        return entity.getId();
    }

    public void update(MeterSaveDto dto) {
        if (getById(dto.getId()) == null) {
            throw new BizException("器具不存在");
        }
        Meter entity = new Meter();
        BeanUtils.copyProperties(dto, entity);
        updateById(entity);
    }

    public void del(String id) {
        if (getById(id) == null) {
            throw new BizException("器具不存在");
        }
        removeById(id);
    }

    /** 导出(按查询条件,F1 范围内;展示值预解析为中文) */
    public List<MeterExportVo> export(MeterQuery query) {
        List<Meter> list = list(query.getQueryWrapper());
        Map<String, String> catMap = categoryMapper.selectList(null).stream()
                .collect(Collectors.toMap(MeterCategory::getCode, MeterCategory::getName, (a, b) -> a));
        Map<String, String> clsMap = classMapper.selectList(null).stream()
                .collect(Collectors.toMap(MeterClass::getCode, MeterClass::getName, (a, b) -> a));
        return list.stream().map(m -> {
            MeterExportVo v = new MeterExportVo();
            v.setDevCode(m.getDevCode());
            v.setName(m.getName());
            v.setModel(m.getModel());
            v.setMeaRange(m.getMeaRange());
            v.setAccuracy(m.getAccuracy());
            v.setCategoryName(m.getCategoryCode() == null ? null : catMap.getOrDefault(m.getCategoryCode(), m.getCategoryCode()));
            v.setClassName(m.getClassCode() == null ? null : clsMap.getOrDefault(m.getClassCode(), m.getClassCode()));
            v.setAbc(ABC_LABEL.getOrDefault(m.getAbcCode(), m.getAbcCode()));
            v.setUsage(m.getUsageCode());
            v.setStrg(STRG_LABEL.getOrDefault(m.getStrgFlag(), m.getStrgFlag()));
            v.setStatus(STATUS_LABEL.getOrDefault(m.getTransStatus(), m.getTransStatus()));
            v.setFacName(m.getFacName());
            v.setFacCode(m.getFacCode());
            v.setCertiNo(m.getCertiNo());
            v.setValidDate(m.getValidDate() == null ? null
                    : new java.text.SimpleDateFormat("yyyy-MM-dd").format(m.getValidDate()));
            return v;
        }).toList();
    }

    /** 台账统计(F1 范围内:总数 + 按流转状态/强检判定/项别分组) */
    public Map<String, Object> stat() {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("total", count());
        // 流转状态分布(中文 label)
        List<Map<String, Object>> byStatus = groupCount("trans_status").stream().map(row -> {
            Object k = row.get("k");
            return Map.of("label", k == null ? "未知" : STATUS_LABEL.getOrDefault(k.toString(), k.toString()),
                    "count", row.get("cnt"));
        }).collect(Collectors.toList());
        r.put("byStatus", byStatus);
        // 强检判定分布
        List<Map<String, Object>> byStrg = groupCount("strg_flag").stream().map(row -> {
            Object k = row.get("k");
            return Map.of("label", k == null ? "未知" : STRG_LABEL.getOrDefault(k.toString(), k.toString()),
                    "count", row.get("cnt"));
        }).collect(Collectors.toList());
        r.put("byStrg", byStrg);
        // 项别分布(取名称,前 15)
        Map<String, String> catMap = categoryMapper.selectList(null).stream()
                .collect(Collectors.toMap(MeterCategory::getCode, MeterCategory::getName, (a, b) -> a));
        List<Map<String, Object>> byCategory = groupCount("category_code").stream()
                .filter(row -> row.get("k") != null)
                .map(row -> {
                    String code = row.get("k").toString();
                    return Map.<String, Object>of("label", catMap.getOrDefault(code, code), "count", row.get("cnt"));
                }).limit(15).collect(Collectors.toList());
        r.put("byCategory", byCategory);
        return r;
    }

    /** 按列分组计数(F1 范围内,经 MeterMapper 过滤) */
    private List<Map<String, Object>> groupCount(String column) {
        return getBaseMapper().selectMaps(new QueryWrapper<Meter>()
                .select(column + " AS k, COUNT(*) AS cnt").groupBy(column).orderByDesc("cnt"));
    }

    /**
     * 批量导入器具(Excel)。orgId=归属机构(可空);
     * 缺省取当前登录用户所属机构(前端无机构上下文时不传 → 否则 org_id=null,使用单位 F1 看不到导入结果)。
     * 默认流转状态 in_use(在用);字典码字段 v1 暂不导入。
     */
    public Map<String, Object> importMeters(MultipartFile file, String orgId) {
        // 未指定归属机构时,默认归属当前登录用户机构
        if (!StringUtils.hasText(orgId)) {
            String userId = AuditContextHolder.getUserIdOrDefault(null);
            if (StringUtils.hasText(userId)) {
                orgId = meterMapper.selectUserOrgId(userId);
            }
        }
        ImportResult<MeterImportVo> r = ExcelUtil.importData(file, MeterImportVo.class);
        List<MeterImportVo> rows = r.getSuccess();

        // 字典反查:中文 → 码
        Map<String, String> statusRev = new HashMap<>();
        STATUS_LABEL.forEach((k, v) -> statusRev.put(v, k));
        Map<String, String> catRev = categoryMapper.selectList(null).stream()
                .collect(Collectors.toMap(MeterCategory::getName, MeterCategory::getCode, (a, b) -> a));
        Map<String, String> clsRev = classMapper.selectList(null).stream()
                .collect(Collectors.toMap(MeterClass::getName, MeterClass::getCode, (a, b) -> a));

        // 去重:查库内已存在的自编号(同机构),+ 批内去重
        Set<String> importDev = rows.stream().map(MeterImportVo::getDevCode)
                .filter(StringUtils::hasText).collect(Collectors.toSet());
        Set<String> existing = new HashSet<>();
        if (!importDev.isEmpty()) {
            QueryWrapper<Meter> qw = new QueryWrapper<Meter>().select("dev_code").in("dev_code", importDev);
            if (StringUtils.hasText(orgId)) {
                qw.eq("org_id", orgId);
            }
            existing = list(qw).stream().map(Meter::getDevCode).filter(StringUtils::hasText)
                    .collect(Collectors.toSet());
        }

        List<Meter> toSave = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        List<Map<String, Object>> skipped = new ArrayList<>();
        for (MeterImportVo vo : rows) {
            String dev = vo.getDevCode();
            if (StringUtils.hasText(dev) && (existing.contains(dev) || !seen.add(dev))) {
                skipped.add(Map.of("devCode", dev, "name", vo.getName() == null ? "" : vo.getName(),
                        "reason", "自编号已存在,跳过"));
                continue;
            }
            Meter m = new Meter();
            m.setName(vo.getName());
            m.setModel(vo.getModel());
            m.setDevCode(dev);
            m.setFacCode(vo.getFacCode());
            m.setFacName(vo.getFacName());
            m.setMeaRange(vo.getMeaRange());
            m.setAccuracy(vo.getAccuracy());
            if (StringUtils.hasText(vo.getCategoryName())) {
                m.setCategoryCode(catRev.get(vo.getCategoryName()));
            }
            if (StringUtils.hasText(vo.getClassName())) {
                m.setClassCode(clsRev.get(vo.getClassName()));
            }
            m.setTransStatus(StringUtils.hasText(vo.getStatusName())
                    ? statusRev.getOrDefault(vo.getStatusName(), "in_use") : "in_use");
            m.setOrgId(orgId);
            toSave.add(m);
        }
        if (!toSave.isEmpty()) {
            saveBatch(toSave);
        }
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("total", r.getTotalRows());
        res.put("success", toSave.size());
        res.put("skipped", skipped.size());
        res.put("fail", r.getErrorCount());
        res.put("skippedDetail", skipped);
        res.put("errors", r.getErrors());
        return res;
    }

    /** 批量逻辑删除 */
    public void batchDelete(List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new BizException("未选择器具");
        }
        removeByIds(ids);
    }

    /** 批量修改流转状态 */
    public void batchUpdateStatus(List<String> ids, String transStatus) {
        if (ids == null || ids.isEmpty()) {
            throw new BizException("未选择器具");
        }
        if (!StringUtils.hasText(transStatus)) {
            throw new BizException("目标状态不能为空");
        }
        update(new UpdateWrapper<Meter>().set("trans_status", transStatus).in("id", ids));
    }

    /** 批量编辑:只更新非空字段(项别/种别/用途/ABC/强检判定) */
    public void batchEdit(cc.oofo.biz.meter.entity.dto.MeterBatchEditDto dto) {
        if (dto.getIds() == null || dto.getIds().isEmpty()) {
            throw new BizException("未选择器具");
        }
        UpdateWrapper<Meter> uw = new UpdateWrapper<Meter>().in("id", dto.getIds());
        boolean any = false;
        if (StringUtils.hasText(dto.getCategoryCode())) {
            uw.set("category_code", dto.getCategoryCode());
            any = true;
        }
        if (StringUtils.hasText(dto.getClassCode())) {
            uw.set("class_code", dto.getClassCode());
            any = true;
        }
        if (StringUtils.hasText(dto.getUsageCode())) {
            uw.set("usage_code", dto.getUsageCode());
            any = true;
        }
        if (StringUtils.hasText(dto.getAbcCode())) {
            uw.set("abc_code", dto.getAbcCode());
            any = true;
        }
        if (StringUtils.hasText(dto.getStrgFlag())) {
            uw.set("strg_flag", dto.getStrgFlag());
            any = true;
        }
        if (!any) {
            throw new BizException("未指定要修改的字段");
        }
        update(uw);
    }

    /** 打印数据:按选中器具返回证书/标签打印所需字段 */
    public List<MeterPrintVo> printData(List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new BizException("未选择器具");
        }
        return listByIds(ids).stream().map(m -> {
            MeterPrintVo v = new MeterPrintVo();
            v.setMetCode(m.getMetCode());
            v.setDevCode(m.getDevCode());
            v.setName(m.getName());
            v.setModel(m.getModel());
            v.setMeaRange(m.getMeaRange());
            v.setAccuracy(m.getAccuracy());
            v.setFacName(m.getFacName());
            v.setCertiNo(m.getCertiNo());
            v.setConfmConclusion(m.getConfmConclusion());
            v.setValidDate(m.getValidDate());
            return v;
        }).toList();
    }

}
