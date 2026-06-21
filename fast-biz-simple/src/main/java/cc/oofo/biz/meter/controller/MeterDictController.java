package cc.oofo.biz.meter.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;

import cc.oofo.biz.meter.entity.MeterCategory;
import cc.oofo.biz.meter.entity.MeterClass;
import cc.oofo.biz.meter.mapper.MeterCategoryMapper;
import cc.oofo.biz.meter.mapper.MeterClassMapper;
import cc.oofo.framework.web.response.Rs;
import lombok.RequiredArgsConstructor;

/**
 * 器具项别/种别 查询(独立业务表,供建档表单级联:项别→种别)
 *
 * @author jlqj 重构
 */
@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/biz/meter-dict")
public class MeterDictController {

    private final MeterCategoryMapper categoryMapper;
    private final MeterClassMapper classMapper;

    /** 全部项别 */
    @GetMapping(path = "/category")
    public Rs<List<MeterCategory>> categories() {
        return Rs.ok(categoryMapper.selectList(
                new QueryWrapper<MeterCategory>().orderByAsc("sort", "code")));
    }

    /** 种别(可按项别码过滤,实现级联) */
    @GetMapping(path = "/class")
    public Rs<List<MeterClass>> classes(@RequestParam(required = false) String categoryCode) {
        QueryWrapper<MeterClass> w = new QueryWrapper<MeterClass>().orderByAsc("sort", "code");
        if (categoryCode != null && !categoryCode.isEmpty()) {
            w.eq("category_code", categoryCode);
        }
        return Rs.ok(classMapper.selectList(w));
    }
}
