package cc.oofo.biz.estimation.controller;

import java.io.InputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.springframework.core.io.InputStreamResource;
import org.springframework.core.task.TaskRejectedException;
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
import cc.oofo.biz.estimation.dto.FeatureUpdateDto;
import cc.oofo.biz.estimation.dto.QuoteCreateDto;
import cc.oofo.biz.estimation.dto.QuoteDetailDto;
import cc.oofo.biz.estimation.dto.QuoteQuery;
import cc.oofo.biz.estimation.dto.QuoteStepsSaveDto;
import cc.oofo.biz.estimation.dto.QuoteUpdateDto;
import cc.oofo.biz.estimation.dto.ReviewDto;
import cc.oofo.biz.estimation.dto.SchemeCostsDto;
import cc.oofo.biz.estimation.dto.TimeFeedbackSaveDto;
import cc.oofo.biz.estimation.analysis.OcrRuntimeStatus;
import cc.oofo.biz.estimation.entity.QuoteTask;
import cc.oofo.biz.estimation.service.QuoteAnalysisService;
import cc.oofo.biz.estimation.service.QuoteService;
import cc.oofo.biz.estimation.service.TimeFeedbackService;
import cc.oofo.framework.web.response.Ps;
import cc.oofo.framework.web.response.Rs;
import cc.oofo.framework.exception.BizException;
import cc.oofo.system.log.annotation.OperationLog;
import cc.oofo.system.log.enums.BusinessType;
import cc.oofo.system.file.entity.SysFile;
import cc.oofo.system.file.service.SysFileService;
import cn.dev33.satoken.stp.StpUtil;
import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
@RequestMapping("/estimation/quote")
public class QuoteController {
    private final QuoteService quoteService;
    private final QuoteAnalysisService analysisService;
    private final SysFileService fileService;
    private final TimeFeedbackService timeFeedbackService;

    @GetMapping
    public Ps<QuoteTask> page(QuoteQuery query) {
        StpUtil.checkPermission("estimation:quote:list");
        return Ps.ok(quoteService.page(query));
    }

    @GetMapping("/{id}")
    public Rs<QuoteDetailDto> detail(@PathVariable String id) {
        StpUtil.checkPermission("estimation:quote:list");
        return Rs.ok(quoteService.detail(id));
    }

    @GetMapping("/{id}/schemes")
    public Rs<List<QuoteDetailDto.SchemeDetail>> schemes(@PathVariable String id) {
        StpUtil.checkPermission("estimation:quote:list");
        return Rs.ok(quoteService.schemes(id));
    }

    @PutMapping("/{id}/time-feedback")
    @OperationLog(title = "回填实际工时", type = BusinessType.UPDATE)
    public Rs<Void> saveTimeFeedback(@PathVariable String id, @RequestBody TimeFeedbackSaveDto dto) {
        StpUtil.checkPermission("estimation:feedback:edit");
        timeFeedbackService.save(id, dto, StpUtil.getLoginIdAsString());
        return Rs.ok();
    }

    @PostMapping
    @OperationLog(title = "创建工时测算任务", type = BusinessType.CREATE)
    public Rs<String> create(@RequestBody QuoteCreateDto dto) {
        StpUtil.checkPermission("estimation:quote:add");
        Rs<String> response = Rs.ok();
        response.setData(quoteService.create(dto));
        return response;
    }

    @DeleteMapping("/{id}/creation-draft")
    @OperationLog(title = "补偿删除新建测算草稿", type = BusinessType.DELETE)
    public Rs<Void> deleteCreationDraft(@PathVariable String id) {
        StpUtil.checkPermission("estimation:quote:add");
        quoteService.deleteCreationDraft(id, StpUtil.getLoginIdAsString());
        return Rs.ok();
    }

    @PutMapping("/{id}")
    @OperationLog(title = "修改工时测算参数", type = BusinessType.UPDATE)
    public Rs<Void> update(@PathVariable String id, @RequestBody QuoteUpdateDto dto) {
        StpUtil.checkPermission("estimation:quote:edit");
        quoteService.updateParameters(id, dto, StpUtil.getLoginIdAsString());
        return Rs.ok();
    }

    @PostMapping("/{id}/drawing")
    @OperationLog(title = "关联测算PDF图纸", type = BusinessType.UPDATE)
    public Rs<Void> attachDrawing(@PathVariable String id, @RequestBody AttachDrawingDto dto) {
        StpUtil.checkPermission("estimation:quote:add");
        quoteService.attachDrawing(id, dto, StpUtil.getLoginIdAsString());
        return Rs.ok();
    }

    @DeleteMapping("/{id}/drawing/{fileId}")
    @OperationLog(title = "清理未关联测算PDF图纸", type = BusinessType.DELETE)
    public Rs<Void> deleteUnattachedDrawing(@PathVariable String id, @PathVariable String fileId) {
        StpUtil.checkPermission("estimation:quote:add");
        quoteService.deleteUnattachedDrawing(id, fileId);
        return Rs.ok();
    }

    @PostMapping("/{id}/analyze")
    @OperationLog(title = "发起图纸分析", type = BusinessType.UPDATE)
    public Rs<Void> analyze(@PathVariable String id) {
        StpUtil.checkPermission("estimation:quote:analyze");
        String operatorId = StpUtil.getLoginIdAsString();
        int generation = quoteService.markAnalyzing(id, operatorId);
        if (generation > 0) {
            try {
                analysisService.analyzeAsync(id, generation);
            } catch (TaskRejectedException e) {
                quoteService.cancelAnalysis(id, operatorId);
                throw new BizException("图纸分析任务繁忙，请稍后重试");
            }
        }
        return Rs.ok();
    }

    @PostMapping("/{id}/analyze/cancel")
    @OperationLog(title = "取消图纸分析", type = BusinessType.UPDATE)
    public Rs<Void> cancelAnalysis(@PathVariable String id) {
        StpUtil.checkPermission("estimation:quote:analyze");
        quoteService.cancelAnalysis(id, StpUtil.getLoginIdAsString());
        return Rs.ok();
    }

    @GetMapping("/{id}/progress")
    public Rs<QuoteTask> progress(@PathVariable String id) {
        StpUtil.checkPermission("estimation:quote:list");
        return Rs.ok(quoteService.required(id));
    }

    @GetMapping("/analysis/ocr-status")
    public Rs<OcrRuntimeStatus> ocrStatus() {
        StpUtil.checkPermission("estimation:quote:list");
        return Rs.ok(analysisService.ocrStatus());
    }

    @PutMapping("/{id}/features")
    @OperationLog(title = "确认图纸识别字段", type = BusinessType.UPDATE)
    public Rs<Void> updateFeatures(@PathVariable String id, @RequestBody FeatureUpdateDto dto) {
        StpUtil.checkPermission("estimation:quote:edit");
        quoteService.updateFeatures(id, dto, StpUtil.getLoginIdAsString());
        return Rs.ok();
    }

    @PostMapping("/{id}/candidate/{candidateId}/select")
    @OperationLog(title = "选择历史相似零件", type = BusinessType.UPDATE)
    public Rs<Void> selectCandidate(@PathVariable String id, @PathVariable String candidateId) {
        StpUtil.checkPermission("estimation:quote:edit");
        quoteService.selectCandidate(id, candidateId, StpUtil.getLoginIdAsString());
        return Rs.ok();
    }

    @GetMapping("/history/search")
    public Rs<java.util.List<QuoteDetailDto.CandidateHistoryPart>> searchHistory(String keyword) {
        StpUtil.checkPermission("estimation:quote:edit");
        return Rs.ok(quoteService.searchHistory(keyword));
    }

    @PostMapping("/{id}/history/{historyPartId}/select")
    @OperationLog(title = "人工指定历史零件", type = BusinessType.UPDATE)
    public Rs<Void> selectHistoryPart(@PathVariable String id, @PathVariable String historyPartId) {
        StpUtil.checkPermission("estimation:quote:edit");
        quoteService.selectHistoryPart(id, historyPartId, StpUtil.getLoginIdAsString());
        return Rs.ok();
    }

    @PutMapping("/scheme/{schemeId}/steps")
    @OperationLog(title = "保存报价方案工序", type = BusinessType.UPDATE)
    public Rs<Void> saveSteps(@PathVariable String schemeId, @RequestBody QuoteStepsSaveDto dto) {
        StpUtil.checkPermission("estimation:quote:edit");
        quoteService.saveSteps(schemeId, dto, StpUtil.getLoginIdAsString());
        return Rs.ok();
    }

    @PutMapping("/scheme/{schemeId}/costs")
    @OperationLog(title = "保存报价方案费用", type = BusinessType.UPDATE)
    public Rs<Void> updateSchemeCosts(@PathVariable String schemeId, @RequestBody SchemeCostsDto dto) {
        StpUtil.checkPermission("estimation:quote:edit");
        quoteService.updateSchemeCosts(schemeId, dto, StpUtil.getLoginIdAsString());
        return Rs.ok();
    }

    @PostMapping("/scheme/{schemeId}/calculate")
    @OperationLog(title = "计算工时与加工报价", type = BusinessType.UPDATE)
    public Rs<Void> calculate(@PathVariable String schemeId) {
        StpUtil.checkPermission("estimation:quote:edit");
        quoteService.calculate(schemeId, StpUtil.getLoginIdAsString());
        return Rs.ok();
    }

    @PostMapping("/{id}/scheme/{schemeId}/select")
    @OperationLog(title = "选择报价方案", type = BusinessType.UPDATE)
    public Rs<Void> chooseScheme(@PathVariable String id, @PathVariable String schemeId) {
        StpUtil.checkPermission("estimation:quote:edit");
        quoteService.chooseScheme(id, schemeId, StpUtil.getLoginIdAsString());
        return Rs.ok();
    }

    @PostMapping("/{id}/scheme/{schemeId}/process-confirm")
    @OperationLog(title = "确认报价工艺方案", type = BusinessType.UPDATE)
    public Rs<Void> confirmProcess(@PathVariable String id, @PathVariable String schemeId) {
        StpUtil.checkPermission("estimation:quote:process:confirm");
        quoteService.confirmProcess(id, schemeId, StpUtil.getLoginIdAsString());
        return Rs.ok();
    }

    @PostMapping("/{id}/submit")
    @OperationLog(title = "提交加工报价审核", type = BusinessType.UPDATE)
    public Rs<Void> submit(@PathVariable String id) {
        StpUtil.checkPermission("estimation:quote:edit");
        quoteService.submit(id, StpUtil.getLoginIdAsString());
        return Rs.ok();
    }

    @PostMapping("/{id}/withdraw")
    @OperationLog(title = "撤回加工报价审核", type = BusinessType.UPDATE)
    public Rs<Void> withdraw(@PathVariable String id) {
        StpUtil.checkPermission("estimation:quote:edit");
        quoteService.withdraw(id, StpUtil.getLoginIdAsString());
        return Rs.ok();
    }

    @PostMapping("/{id}/review")
    @OperationLog(title = "审核加工报价", type = BusinessType.UPDATE)
    public Rs<Void> review(@PathVariable String id, @RequestBody ReviewDto dto) {
        StpUtil.checkPermission("estimation:quote:review");
        quoteService.review(id, dto, StpUtil.getLoginIdAsString());
        return Rs.ok();
    }

    @PostMapping("/{id}/finalize")
    @OperationLog(title = "定稿加工报价", type = BusinessType.UPDATE)
    public Rs<Void> finalizeQuote(@PathVariable String id) {
        StpUtil.checkPermission("estimation:quote:finalize");
        quoteService.finalizeQuote(id, StpUtil.getLoginIdAsString());
        return Rs.ok();
    }

    @PostMapping("/{id}/void")
    @OperationLog(title = "作废加工报价", type = BusinessType.UPDATE)
    public Rs<Void> voidQuote(@PathVariable String id, @RequestBody ReviewDto dto) {
        StpUtil.checkPermission("estimation:quote:void");
        quoteService.voidQuote(id, StpUtil.getLoginIdAsString(), dto == null ? null : dto.getComment());
        return Rs.ok();
    }

    @PostMapping("/{id}/archive-history")
    @OperationLog(title = "沉淀定稿历史样本", type = BusinessType.CREATE)
    public Rs<String> archiveHistory(@PathVariable String id) {
        StpUtil.checkPermission("estimation:history:manage");
        return Rs.ok(quoteService.archiveHistory(id, StpUtil.getLoginIdAsString()));
    }

    @PostMapping("/{id}/copy")
    @OperationLog(title = "复制加工报价新版本", type = BusinessType.CREATE)
    public Rs<String> copyVersion(@PathVariable String id) {
        StpUtil.checkPermission("estimation:quote:add");
        Rs<String> response = Rs.ok();
        response.setData(quoteService.copyVersion(id, StpUtil.getLoginIdAsString()));
        return response;
    }

    @DeleteMapping("/{id}")
    @OperationLog(title = "删除工时测算草稿", type = BusinessType.DELETE)
    public Rs<Void> deleteDraft(@PathVariable String id) {
        StpUtil.checkPermission("estimation:quote:edit");
        quoteService.deleteDraft(id);
        return Rs.ok();
    }

    @GetMapping("/{id}/drawing")
    public ResponseEntity<InputStreamResource> drawing(@PathVariable String id) {
        StpUtil.checkPermission("estimation:quote:drawing:download");
        SysFile file = quoteService.drawingFile(id);
        InputStream input = fileService.download(file.getId());
        String filename = encodedFilename(file, "drawing.pdf");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename*=UTF-8''" + filename)
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.APPLICATION_PDF)
                .body(new InputStreamResource(input));
    }

    @GetMapping("/{id}/preview/{pageNo}")
    public ResponseEntity<InputStreamResource> drawingPreview(@PathVariable String id,
            @PathVariable int pageNo) {
        StpUtil.checkPermission("estimation:quote:list");
        SysFile file = quoteService.drawingPreviewFile(id, pageNo);
        InputStream input = fileService.download(file.getId());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=page-" + pageNo + ".jpg")
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.IMAGE_JPEG)
                .body(new InputStreamResource(input));
    }

    @GetMapping("/{id}/candidate/{candidateId}/drawing")
    public ResponseEntity<InputStreamResource> candidateDrawing(@PathVariable String id,
            @PathVariable String candidateId) {
        StpUtil.checkPermission("estimation:quote:drawing:download");
        SysFile file = quoteService.candidateDrawingFile(id, candidateId);
        InputStream input = fileService.download(file.getId());
        String filename = encodedFilename(file, "history-drawing");
        MediaType mediaType = MediaType.APPLICATION_OCTET_STREAM;
        if (file.getContentType() != null && !file.getContentType().isBlank()) {
            try {
                MediaType parsed = MediaType.parseMediaType(file.getContentType());
                if (MediaType.APPLICATION_PDF.equals(parsed)
                        || ("image".equals(parsed.getType())
                                && !"svg+xml".equalsIgnoreCase(parsed.getSubtype()))) {
                    mediaType = parsed;
                }
            } catch (IllegalArgumentException ignored) {
                // 非法历史 Content-Type 按二进制下载，避免响应头注入或接口失败。
            }
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename*=UTF-8''" + filename)
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header("X-Content-Type-Options", "nosniff")
                .contentType(mediaType)
                .body(new InputStreamResource(input));
    }

    @GetMapping("/{id}/export")
    @OperationLog(title = "导出加工报价单", type = BusinessType.EXPORT, saveResponse = false)
    public ResponseEntity<byte[]> export(@PathVariable String id) {
        StpUtil.checkPermission("estimation:quote:export");
        QuoteTask task = quoteService.required(id);
        String filename = URLEncoder.encode(task.getTaskNo() + "-加工报价.csv", StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + filename)
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .body(quoteService.exportCsv(id, StpUtil.getLoginIdAsString()));
    }

    private static String encodedFilename(SysFile file, String fallback) {
        String originalName = file.getOriginalName();
        return URLEncoder.encode(originalName == null || originalName.isBlank() ? fallback : originalName,
                StandardCharsets.UTF_8);
    }
}
