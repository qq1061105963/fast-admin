package cc.oofo.biz.estimation.controller;

import java.io.InputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cc.oofo.biz.estimation.dto.AttachDrawingDto;
import cc.oofo.biz.estimation.dto.HistoryImportReport;
import cc.oofo.biz.estimation.dto.HistoryPartListDto;
import cc.oofo.biz.estimation.dto.MasterQuery;
import cc.oofo.biz.estimation.entity.EquipmentRate;
import cc.oofo.biz.estimation.entity.HistoryPart;
import cc.oofo.biz.estimation.entity.HistoryStep;
import cc.oofo.biz.estimation.entity.MaterialPrice;
import cc.oofo.biz.estimation.entity.PricingRule;
import cc.oofo.biz.estimation.entity.ProcessDefinition;
import cc.oofo.biz.estimation.service.MasterDataService;
import cc.oofo.biz.estimation.service.HistoryImportService;
import cc.oofo.biz.estimation.service.HistoryDrawingService;
import cc.oofo.framework.exception.BizException;
import cc.oofo.framework.web.response.Ps;
import cc.oofo.framework.web.response.Rs;
import cc.oofo.system.log.annotation.OperationLog;
import cc.oofo.system.log.enums.BusinessType;
import cc.oofo.system.file.entity.SysFile;
import cc.oofo.system.file.service.SysFileService;
import cn.dev33.satoken.stp.StpUtil;
import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
@RequestMapping("/estimation/master")
public class MasterDataController {
    private final MasterDataService service;
    private final HistoryImportService historyImportService;
    private final HistoryDrawingService historyDrawingService;
    private final SysFileService fileService;

    @GetMapping("/process") public Ps<ProcessDefinition> processes(MasterQuery q) { check(); return Ps.ok(service.pageProcesses(q)); }
    @PostMapping("/process") @OperationLog(title="保存标准工序", type=BusinessType.UPDATE)
    public Rs<Void> saveProcess(@RequestBody ProcessDefinition v) { check(); service.saveProcess(v); return Rs.ok(); }

    @GetMapping("/rate") public Ps<EquipmentRate> rates(MasterQuery q) { check(); return Ps.ok(service.pageRates(q)); }
    @PostMapping("/rate") @OperationLog(title="保存设备费率", type=BusinessType.UPDATE)
    public Rs<Void> saveRate(@RequestBody EquipmentRate v) { check(); service.saveRate(v); return Rs.ok(); }

    @GetMapping("/material") public Ps<MaterialPrice> materials(MasterQuery q) { check(); return Ps.ok(service.pageMaterials(q)); }
    @PostMapping("/material") @OperationLog(title="保存材料价格", type=BusinessType.UPDATE)
    public Rs<Void> saveMaterial(@RequestBody MaterialPrice v) { check(); service.saveMaterial(v); return Rs.ok(); }

    @GetMapping("/rule") public Ps<PricingRule> rules(MasterQuery q) { check(); return Ps.ok(service.pageRules(q)); }
    @PostMapping("/rule") @OperationLog(title="保存报价规则", type=BusinessType.UPDATE)
    public Rs<Void> saveRule(@RequestBody PricingRule v) { check(); service.saveRule(v); return Rs.ok(); }

    @GetMapping("/history")
    public Ps<HistoryPartListDto> history(MasterQuery q) {
        StpUtil.checkPermission("estimation:history:manage");
        var page = service.pageHistory(q);
        return Ps.ok(page.getRecords().stream().map(HistoryPartListDto::from).toList(), page.getTotal());
    }
    @PostMapping("/history") @OperationLog(title="保存历史零件", type=BusinessType.UPDATE)
    public Rs<Void> saveHistory(@RequestBody HistoryPart v) { StpUtil.checkPermission("estimation:history:manage"); service.saveHistory(v); return Rs.ok(); }
    @GetMapping("/history/{id}/steps") public Rs<List<HistoryStep>> historySteps(@PathVariable String id) { StpUtil.checkPermission("estimation:history:manage"); return Rs.ok(service.historySteps(id)); }
    @PutMapping("/history/{id}/steps") @OperationLog(title="保存历史零件工序", type=BusinessType.UPDATE)
    public Rs<Void> saveHistorySteps(@PathVariable String id, @RequestBody List<HistoryStep> v) { StpUtil.checkPermission("estimation:history:manage"); service.saveHistorySteps(id, v); return Rs.ok(); }
    @PostMapping("/history/{id}/drawing") @OperationLog(title="关联历史零件图纸", type=BusinessType.UPDATE)
    public Rs<Void> attachHistoryDrawing(@PathVariable String id, @RequestBody AttachDrawingDto dto) {
        StpUtil.checkPermission("estimation:history:manage");
        historyDrawingService.attach(id, dto == null ? null : dto.getFileId());
        return Rs.ok();
    }
    @GetMapping("/history/{id}/drawing")
    public ResponseEntity<InputStreamResource> historyDrawing(@PathVariable String id) {
        StpUtil.checkPermission("estimation:history:manage");
        StpUtil.checkPermission("estimation:quote:drawing:download");
        SysFile file = historyDrawingService.drawingFile(id);
        if (file.getExt() == null || file.getExt().isBlank()) {
            throw new BizException("历史零件图纸格式信息缺失");
        }
        String ext = file.getExt().toLowerCase();
        String originalName = file.getOriginalName();
        if (originalName == null || originalName.isBlank()) originalName = "history-drawing." + ext;
        InputStream input = fileService.download(file.getId());
        String filename = URLEncoder.encode(originalName, StandardCharsets.UTF_8);
        MediaType mediaType = switch (ext) {
            case "pdf" -> MediaType.APPLICATION_PDF;
            case "png" -> MediaType.IMAGE_PNG;
            default -> MediaType.IMAGE_JPEG;
        };
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename*=UTF-8''" + filename)
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header("X-Content-Type-Options", "nosniff")
                .contentType(mediaType)
                .body(new InputStreamResource(input));
    }
    @DeleteMapping("/history/{id}/drawing") @OperationLog(title="移除历史零件图纸", type=BusinessType.DELETE)
    public Rs<Void> detachHistoryDrawing(@PathVariable String id) {
        StpUtil.checkPermission("estimation:history:manage");
        historyDrawingService.detach(id);
        return Rs.ok();
    }
    @DeleteMapping("/history/{id}/drawing/{fileId}") @OperationLog(title="清理未关联历史零件图纸", type=BusinessType.DELETE)
    public Rs<Void> deleteUnattachedHistoryDrawing(@PathVariable String id, @PathVariable String fileId) {
        StpUtil.checkPermission("estimation:history:manage");
        historyDrawingService.deleteUnattached(id, fileId);
        return Rs.ok();
    }
    @PostMapping("/history/import/{fileId}") @OperationLog(title="导入历史零件工时", type=BusinessType.IMPORT)
    public Rs<HistoryImportReport> importHistory(@PathVariable String fileId) { StpUtil.checkPermission("estimation:history:manage"); return Rs.ok(historyImportService.importFile(fileId)); }
    @DeleteMapping("/history/import/{fileId}") @OperationLog(title="清理失败的历史工时导入文件", type=BusinessType.DELETE)
    public Rs<Void> deleteHistoryImportFile(@PathVariable String fileId) { StpUtil.checkPermission("estimation:history:manage"); historyImportService.deleteImportFile(fileId); return Rs.ok(); }

    @DeleteMapping("/{type}/{id}") @OperationLog(title="删除工时测算基础数据", type=BusinessType.DELETE)
    public Rs<Void> delete(@PathVariable String type, @PathVariable String id) { check(); service.delete(type, id); return Rs.ok(); }

    private void check() { StpUtil.checkPermission("estimation:master:manage"); }
}
