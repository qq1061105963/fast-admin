package cc.oofo.system.file.controller;

import java.io.InputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import cc.oofo.framework.exception.BizException;
import cc.oofo.framework.web.response.Ps;
import cc.oofo.framework.web.response.Rs;
import cc.oofo.system.file.entity.SysFile;
import cc.oofo.system.file.entity.dto.SysFileListDto;
import cc.oofo.system.file.entity.dto.SysFileUploadDto;
import cc.oofo.system.file.entity.query.SysFileQuery;
import cc.oofo.system.file.service.SysFileService;
import cc.oofo.system.file.spi.FileAccessPolicy;
import cc.oofo.system.file.spi.FileUploadPolicy;
import cc.oofo.system.log.annotation.OperationLog;
import cc.oofo.system.log.enums.BusinessType;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.stp.StpUtil;
import lombok.RequiredArgsConstructor;

/**
 * 文件控制器
 *
 * @author Sir丶雨轩
 */
@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/system/file")
public class SysFileController {

    private final SysFileService service;
    private final List<FileUploadPolicy> uploadPolicies;
    private final List<FileAccessPolicy> accessPolicies;

    @GetMapping
    public Ps<SysFileListDto> page(SysFileQuery query) {
        StpUtil.checkPermission("system:file:list");
        return Ps.ok(service.page(query, protectedBizTypes()));
    }

    @PostMapping(path = "/upload")
    @OperationLog(title = "系统文件上传", type = BusinessType.CREATE,
            saveRequest = false, saveResponse = false)
    public Rs<SysFileUploadDto> upload(@RequestPart("file") MultipartFile file,
                                      @RequestParam(required = false) String bizType,
                                      @RequestParam(required = false) String bizId) {
        checkUploadPermission(file, bizType, bizId);
        SysFile uploaded = service.upload(file, bizType, bizId);
        return Rs.ok(SysFileUploadDto.from(uploaded, !isProtectedBizType(bizType)));
    }

    private void checkUploadPermission(MultipartFile file, String bizType, String bizId) {
        for (FileUploadPolicy policy : uploadPolicies) {
            if (policy.supports(bizType)) {
                policy.check(file, bizType, bizId);
                return;
            }
        }
        if (isProtectedBizType(bizType)) {
            throw new NotPermissionException("受保护业务文件必须通过对应业务上传策略校验");
        }
        StpUtil.checkPermission("system:file:upload");
    }

    @GetMapping(path = "/{id}/download")
    @OperationLog(title = "系统文件下载", type = BusinessType.QUERY,
            saveResponse = false)
    public ResponseEntity<InputStreamResource> download(@PathVariable String id) {
        StpUtil.checkPermission("system:file:download");
        SysFile f = service.getById(id);
        if (f == null) {
            throw new BizException("文件不存在");
        }
        checkGenericDownload(f);
        InputStream in = service.download(id);
        String filename = URLEncoder.encode(f.getOriginalName(), StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + filename)
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header(HttpHeaders.PRAGMA, "no-cache")
                .header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(new InputStreamResource(in));
    }

    private Set<String> protectedBizTypes() {
        return accessPolicies.stream()
                .flatMap(policy -> policy.protectedBizTypes().stream())
                .collect(Collectors.toUnmodifiableSet());
    }

    private boolean isProtectedBizType(String bizType) {
        return accessPolicies.stream().anyMatch(policy -> policy.supports(bizType));
    }

    private void checkGenericDownload(SysFile file) {
        for (FileAccessPolicy policy : accessPolicies) {
            if (policy.supports(file.getBizType())) {
                policy.checkGenericDownload(file);
            }
        }
    }

    @DeleteMapping(path = "/{id}")
    @OperationLog(title = "系统文件删除", type = BusinessType.DELETE)
    public Rs<Void> del(@PathVariable String id) {
        StpUtil.checkPermission("system:file:delete");
        service.del(id);
        return Rs.ok();
    }

}
