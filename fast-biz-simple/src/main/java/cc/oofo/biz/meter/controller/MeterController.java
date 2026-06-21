package cc.oofo.biz.meter.controller;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

import cc.oofo.biz.meter.entity.Meter;
import cc.oofo.biz.meter.entity.dto.MeterSaveDto;
import cc.oofo.biz.meter.entity.query.MeterQuery;
import cc.oofo.biz.meter.entity.vo.MeterExportVo;
import cc.oofo.biz.meter.service.MeterService;
import cc.oofo.framework.excel.ExcelUtil;
import cc.oofo.framework.web.response.Ps;
import cc.oofo.framework.web.response.Rs;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

/**
 * 器具台账 Controller(由老 t_meters 迁移而来)
 *
 * @author jlqj 重构
 */
@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/biz/meter")
public class MeterController {

    private final MeterService meterService;

    /** 分页查询(返回 {items,total},对接 vxe-table) */
    @GetMapping
    public Ps<Meter> page(MeterQuery query) {
        return Ps.ok(meterService.page(query));
    }

    /** 台账统计(F1 范围内:总数+流转状态/强检判定/项别分布) */
    @GetMapping(path = "/stat")
    public Rs<Map<String, Object>> stat() {
        return Rs.ok(meterService.stat());
    }

    /** 导出 Excel(按查询条件 + F1 范围) */
    @GetMapping(path = "/export")
    public void export(HttpServletResponse response, MeterQuery query) {
        ExcelUtil.export(response, "器具台账", MeterExportVo.class, meterService.export(query));
    }

    /** 详情 */
    @GetMapping(path = "/{id}")
    public Rs<Meter> detail(@PathVariable String id) {
        return Rs.ok(meterService.detail(id));
    }

    /** 新增,返回 {id:新器具ID}(供前端随后挂证书;包成对象避免命中 Rs.ok(String) 的 message 重载) */
    @PostMapping
    public Rs<java.util.Map<String, String>> add(@RequestBody MeterSaveDto dto) {
        return Rs.ok(java.util.Map.of("id", meterService.add(dto)));
    }

    @PutMapping
    public Rs<Void> update(@RequestBody MeterSaveDto dto) {
        meterService.update(dto);
        return Rs.ok();
    }

    @DeleteMapping(path = "/{id}")
    public Rs<Void> del(@PathVariable String id) {
        meterService.del(id);
        return Rs.ok();
    }

}
