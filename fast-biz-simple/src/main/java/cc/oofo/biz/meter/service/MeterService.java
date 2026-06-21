package cc.oofo.biz.meter.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import cc.oofo.biz.meter.entity.Meter;
import cc.oofo.biz.meter.entity.MeterCategory;
import cc.oofo.biz.meter.entity.MeterClass;
import cc.oofo.biz.meter.entity.dto.MeterSaveDto;
import cc.oofo.biz.meter.entity.query.MeterQuery;
import cc.oofo.biz.meter.entity.vo.MeterExportVo;
import cc.oofo.biz.meter.mapper.MeterCategoryMapper;
import cc.oofo.biz.meter.mapper.MeterClassMapper;
import cc.oofo.framework.core.service.BaseService;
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
        return page(query.getMPPage(), query.getQueryWrapper());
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

}
