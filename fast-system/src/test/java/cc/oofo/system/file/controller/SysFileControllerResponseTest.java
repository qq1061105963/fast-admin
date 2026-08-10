package cc.oofo.system.file.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;

import cc.oofo.system.file.entity.SysFile;
import cc.oofo.system.file.spi.FileAccessPolicy;
import cc.oofo.system.file.service.SysFileService;
import cc.oofo.system.file.spi.FileUploadPolicy;
import cn.dev33.satoken.stp.StpUtil;

class SysFileControllerResponseTest {

    @Test
    void businessUploadPolicyScopesSharedUploadEndpoint() {
        SysFileService service = mock(SysFileService.class);
        FileUploadPolicy policy = mock(FileUploadPolicy.class);
        MultipartFile file = mock(MultipartFile.class);
        when(service.upload(file, "machining_quote_drawing", "task-1")).thenReturn(new SysFile());
        when(policy.supports("machining_quote_drawing")).thenReturn(true);
        SysFileController controller = new SysFileController(service, List.of(policy), List.of());

        try (var stp = mockStatic(StpUtil.class)) {
            controller.upload(file, "machining_quote_drawing", "task-1");

            verify(policy).check(file, "machining_quote_drawing", "task-1");
            stp.verify(() -> StpUtil.checkPermission("system:file:upload"), never());
        }
    }

    @Test
    void unknownBusinessTypeStillRequiresSystemUploadPermission() {
        SysFileService service = mock(SysFileService.class);
        MultipartFile file = mock(MultipartFile.class);
        when(service.upload(file, "unexpected_business", "id-1")).thenReturn(new SysFile());
        SysFileController controller = new SysFileController(service, List.of(), List.of());

        try (var stp = mockStatic(StpUtil.class)) {
            controller.upload(file, "unexpected_business", "id-1");

            stp.verify(() -> StpUtil.checkPermission("system:file:upload"));
        }
    }

    @Test
    void systemFileIsNotCachedOrContentSniffed() {
        SysFileService service = mock(SysFileService.class);
        SysFile file = new SysFile();
        file.setId("file-1");
        file.setOriginalName("加工图纸.pdf");
        when(service.getById("file-1")).thenReturn(file);
        when(service.download("file-1"))
                .thenReturn(new ByteArrayInputStream(new byte[] { 1, 2, 3 }));
        SysFileController controller = new SysFileController(service, List.of(), List.of());

        ResponseEntity<InputStreamResource> response;
        try (var ignored = mockStatic(StpUtil.class)) {
            response = controller.download("file-1");
        }

        assertEquals("no-store", response.getHeaders().getFirst(HttpHeaders.CACHE_CONTROL));
        assertEquals("no-cache", response.getHeaders().getFirst(HttpHeaders.PRAGMA));
        assertEquals("nosniff", response.getHeaders().getFirst("X-Content-Type-Options"));
    }

    @Test
    void pagePassesProtectedBusinessTypesToSqlBackedService() {
        SysFileService service = mock(SysFileService.class);
        FileAccessPolicy policy = mock(FileAccessPolicy.class);
        when(policy.protectedBizTypes()).thenReturn(Set.of("protected_business"));
        SysFileController controller = new SysFileController(service, List.of(), List.of(policy));
        var query = new cc.oofo.system.file.entity.query.SysFileQuery();
        when(service.page(query, Set.of("protected_business")))
                .thenReturn(new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>());

        try (var ignored = mockStatic(StpUtil.class)) {
            controller.page(query);
        }

        verify(service).page(query, Set.of("protected_business"));
    }
}
