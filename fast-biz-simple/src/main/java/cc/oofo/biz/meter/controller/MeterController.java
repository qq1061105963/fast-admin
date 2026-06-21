package cc.oofo.biz.meter.controller;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

import cc.oofo.biz.meter.entity.Meter;
import cc.oofo.biz.meter.entity.dto.MeterBatchDto;
import cc.oofo.biz.meter.entity.dto.MeterSaveDto;
import cc.oofo.biz.meter.entity.query.MeterQuery;
import cc.oofo.biz.meter.entity.vo.MeterExportVo;
import cc.oofo.biz.meter.entity.vo.MeterImportVo;
import cc.oofo.biz.meter.entity.vo.MeterPrintVo;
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

    /** 下载导入模板 */
    @GetMapping(path = "/import-template")
    public void importTemplate(HttpServletResponse response) {
        ExcelUtil.exportTemplate(response, "器具导入模板", MeterImportVo.class);
    }

    /** 批量导入器具(Excel);orgId=归属机构(前端传当前机构,可空) */
    @PostMapping(path = "/import")
    public Rs<Map<String, Object>> importExcel(@RequestPart("file") MultipartFile file,
            @RequestParam(required = false) String orgId) {
        return Rs.ok(meterService.importMeters(file, orgId));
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

    /** 批量删除 */
    @PostMapping(path = "/batch-delete")
    public Rs<Void> batchDelete(@RequestBody MeterBatchDto dto) {
        meterService.batchDelete(dto.getIds());
        return Rs.ok();
    }

    /** 批量修改流转状态 */
    @PostMapping(path = "/batch-status")
    public Rs<Void> batchStatus(@RequestBody MeterBatchDto dto) {
        meterService.batchUpdateStatus(dto.getIds(), dto.getTransStatus());
        return Rs.ok();
    }

    /** 打印数据(选中器具的证书/标签打印字段;前端渲染打印) */
    @PostMapping(path = "/print")
    public Rs<List<MeterPrintVo>> print(@RequestBody MeterBatchDto dto) {
        return Rs.ok(meterService.printData(dto.getIds()));
    }

    /** 批量编辑(只改非空字段:项别/种别/用途/ABC/强检判定) */
    @PostMapping(path = "/batch-update")
    public Rs<Void> batchUpdate(@RequestBody cc.oofo.biz.meter.entity.dto.MeterBatchEditDto dto) {
        meterService.batchEdit(dto);
        return Rs.ok();
    }

}
