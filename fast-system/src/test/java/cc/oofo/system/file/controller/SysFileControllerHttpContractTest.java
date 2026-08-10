package cc.oofo.system.file.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.multipart.MultipartFile;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import cc.oofo.framework.exception.handler.GlobalExceptionHandler;
import cc.oofo.system.file.entity.SysFile;
import cc.oofo.system.file.entity.dto.SysFileListDto;
import cc.oofo.system.file.service.SysFileService;
import cc.oofo.system.file.spi.FileAccessPolicy;
import cc.oofo.system.file.spi.FileUploadPolicy;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.stp.StpUtil;

class SysFileControllerHttpContractTest {

    @Test
    void ordinaryUploadKeepsPublicUrlWithoutExposingInternalFields() throws Exception {
        SysFileService service = mock(SysFileService.class);
        FileAccessPolicy policy = mock(FileAccessPolicy.class);
        SysFile file = uploadedFile("ordinary-file", "user_avatar");
        when(service.upload(any(MultipartFile.class), eq("user_avatar"), eq("user-1"))).thenReturn(file);
        MockMvc mockMvc = mockMvc(service, policy);

        try (var ignored = mockStatic(StpUtil.class)) {
            mockMvc.perform(multipart("/system/file/upload")
                            .file("file", new byte[] { 1 })
                            .param("bizType", "user_avatar")
                            .param("bizId", "user-1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.id").value("ordinary-file"))
                    .andExpect(jsonPath("$.data.url").value("https://files.example/avatar.png"))
                    .andExpect(jsonPath("$.data.storageKey").doesNotExist())
                    .andExpect(jsonPath("$.data.configId").doesNotExist())
                    .andExpect(jsonPath("$.data.bizId").doesNotExist())
                    .andExpect(jsonPath("$.data.bizType").doesNotExist());
        }
    }

    @Test
    void protectedUploadHidesUrlAndInternalFields() throws Exception {
        SysFileService service = mock(SysFileService.class);
        FileAccessPolicy policy = mock(FileAccessPolicy.class);
        FileUploadPolicy uploadPolicy = mock(FileUploadPolicy.class);
        SysFile file = uploadedFile("protected-file", "machining_quote_drawing");
        when(policy.supports("machining_quote_drawing")).thenReturn(true);
        when(uploadPolicy.supports("machining_quote_drawing")).thenReturn(true);
        when(service.upload(any(MultipartFile.class), eq("machining_quote_drawing"), eq("task-1")))
                .thenReturn(file);
        SysFileController controller = new SysFileController(service, List.of(uploadPolicy), List.of(policy));
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        try (var ignored = mockStatic(StpUtil.class)) {
            mockMvc.perform(multipart("/system/file/upload")
                            .file("file", new byte[] { 1 })
                            .param("bizType", "machining_quote_drawing")
                            .param("bizId", "task-1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.id").value("protected-file"))
                    .andExpect(jsonPath("$.data.url").doesNotExist())
                    .andExpect(jsonPath("$.data.storageKey").doesNotExist())
                    .andExpect(jsonPath("$.data.configId").doesNotExist())
                    .andExpect(jsonPath("$.data.bizId").doesNotExist())
                    .andExpect(jsonPath("$.data.bizType").doesNotExist());
        }
    }

    @Test
    void genericUploadPermissionCannotBypassAProtectedBusinessPolicy() throws Exception {
        SysFileService service = mock(SysFileService.class);
        FileAccessPolicy accessPolicy = mock(FileAccessPolicy.class);
        FileUploadPolicy uploadPolicy = mock(FileUploadPolicy.class);
        SysFile file = uploadedFile("protected-file", "machining_quote_drawing");
        when(uploadPolicy.supports("machining_quote_drawing")).thenReturn(true);
        when(service.upload(any(MultipartFile.class), eq("machining_quote_drawing"), eq("task-1")))
                .thenReturn(file);
        SysFileController controller = new SysFileController(
                service, List.of(uploadPolicy), List.of(accessPolicy));
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        try (var stp = mockStatic(StpUtil.class)) {
            when(StpUtil.hasPermission("system:file:upload")).thenReturn(true);

            mockMvc.perform(multipart("/system/file/upload")
                            .file("file", new byte[] { 1 })
                            .param("bizType", "machining_quote_drawing")
                            .param("bizId", "task-1"))
                    .andExpect(status().isOk());

            verify(uploadPolicy).check(any(MultipartFile.class), eq("machining_quote_drawing"), eq("task-1"));
            stp.verify(() -> StpUtil.checkPermission("system:file:upload"), never());
        }
    }

    @Test
    void internalProtectedTypeWithoutAnUploadPolicyCannotUseGenericUpload() throws Exception {
        SysFileService service = mock(SysFileService.class);
        FileAccessPolicy accessPolicy = mock(FileAccessPolicy.class);
        when(accessPolicy.supports("machining_quote_export")).thenReturn(true);
        SysFileController controller = new SysFileController(service, List.of(), List.of(accessPolicy));
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        try (var stp = mockStatic(StpUtil.class)) {
            when(StpUtil.hasPermission("system:file:upload")).thenReturn(true);

            mockMvc.perform(multipart("/system/file/upload")
                            .file("file", new byte[] { 1 })
                            .param("bizType", "machining_quote_export")
                            .param("bizId", "task-1"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value(403));

            verify(service, never()).upload(any(MultipartFile.class), any(), any());
        }
    }

    @Test
    void protectedBusinessFileCannotBeDownloadedThroughGenericEndpoint() throws Exception {
        SysFileService service = mock(SysFileService.class);
        FileAccessPolicy policy = mock(FileAccessPolicy.class);
        SysFile file = new SysFile();
        file.setId("protected-file");
        file.setBizType("machining_quote_drawing");
        when(service.getById("protected-file")).thenReturn(file);
        when(policy.supports("machining_quote_drawing")).thenReturn(true);
        doThrow(new NotPermissionException("use dedicated endpoint"))
                .when(policy).checkGenericDownload(file);
        MockMvc mockMvc = mockMvc(service, policy);

        try (var ignored = mockStatic(StpUtil.class)) {
            mockMvc.perform(get("/system/file/protected-file/download"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value(403));
        }

        verify(service, never()).download("protected-file");
    }

    @Test
    void unknownBusinessTypeKeepsGenericDownloadBehavior() throws Exception {
        SysFileService service = mock(SysFileService.class);
        FileAccessPolicy policy = mock(FileAccessPolicy.class);
        SysFile file = new SysFile();
        file.setId("ordinary-file");
        file.setOriginalName("ordinary.txt");
        file.setBizType("ordinary_business");
        when(service.getById("ordinary-file")).thenReturn(file);
        when(service.download("ordinary-file")).thenReturn(new ByteArrayInputStream(new byte[] { 1 }));
        MockMvc mockMvc = mockMvc(service, policy);

        try (var ignored = mockStatic(StpUtil.class)) {
            mockMvc.perform(get("/system/file/ordinary-file/download"))
                    .andExpect(status().isOk());
        }

        verify(service).download("ordinary-file");
    }

    @Test
    void genericFilePageDoesNotExposeStorageOrBusinessIdentifiers() throws Exception {
        SysFileService service = mock(SysFileService.class);
        FileAccessPolicy policy = mock(FileAccessPolicy.class);
        when(policy.protectedBizTypes()).thenReturn(Set.of("machining_quote_drawing"));
        SysFileListDto item = SysFileListDto.builder()
                .id("ordinary-file")
                .originalName("ordinary.txt")
                .bizType("ordinary_business")
                .build();
        Page<SysFileListDto> page = new Page<>();
        page.setRecords(List.of(item));
        page.setTotal(1);
        when(service.page(any(), anySet())).thenReturn(page);
        MockMvc mockMvc = mockMvc(service, policy);

        try (var ignored = mockStatic(StpUtil.class)) {
            mockMvc.perform(get("/system/file"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.items[0].id").value("ordinary-file"))
                    .andExpect(jsonPath("$.data.items[0].storageKey").doesNotExist())
                    .andExpect(jsonPath("$.data.items[0].url").doesNotExist())
                    .andExpect(jsonPath("$.data.items[0].bizId").doesNotExist());
        }
    }

    private static MockMvc mockMvc(SysFileService service, FileAccessPolicy policy) {
        SysFileController controller = new SysFileController(service, List.of(), List.of(policy));
        return MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private static SysFile uploadedFile(String id, String bizType) {
        SysFile file = new SysFile();
        file.setId(id);
        file.setUrl("https://files.example/avatar.png");
        file.setStorageKey("private/storage-key");
        file.setConfigId("config-1");
        file.setBizType(bizType);
        file.setBizId("internal-business-id");
        return file;
    }
}
