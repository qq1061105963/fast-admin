package cc.oofo.biz.estimation.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import cc.oofo.biz.estimation.dto.QuoteCreateDto;
import cc.oofo.biz.estimation.service.QuoteAnalysisService;
import cc.oofo.biz.estimation.service.QuoteService;
import cc.oofo.biz.estimation.service.TimeFeedbackService;
import cc.oofo.framework.exception.handler.GlobalExceptionHandler;
import cc.oofo.system.file.service.SysFileService;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.stp.StpUtil;

class QuoteControllerHttpContractTest {

    private QuoteService quoteService;
    private QuoteAnalysisService analysisService;
    private SysFileService fileService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        quoteService = mock(QuoteService.class);
        analysisService = mock(QuoteAnalysisService.class);
        fileService = mock(SysFileService.class);
        QuoteController controller = new QuoteController(quoteService, analysisService, fileService,
                mock(TimeFeedbackService.class));
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void deniedListRequestReturnsRealHttp403WithoutCallingBusinessService() throws Exception {
        try (var stp = mockStatic(StpUtil.class)) {
            stp.when(() -> StpUtil.checkPermission("estimation:quote:list"))
                    .thenThrow(new NotPermissionException("estimation:quote:list", "login"));

            mockMvc.perform(get("/estimation/quote"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value(403))
                    .andExpect(jsonPath("$.message").value("您没有访问该资源的权限"));

            verifyNoInteractions(quoteService);
        }
    }

    @Test
    void deniedOriginalDrawingRequestCannotResolveOrDownloadAFile() throws Exception {
        try (var stp = mockStatic(StpUtil.class)) {
            stp.when(() -> StpUtil.checkPermission("estimation:quote:drawing:download"))
                    .thenThrow(new NotPermissionException("estimation:quote:drawing:download", "login"));

            mockMvc.perform(get("/estimation/quote/task-1/drawing"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value(403));

            verifyNoInteractions(quoteService, fileService);
        }
    }

    @Test
    void deniedReviewRequestDoesNotChangeQuoteState() throws Exception {
        try (var stp = mockStatic(StpUtil.class)) {
            stp.when(() -> StpUtil.checkPermission("estimation:quote:review"))
                    .thenThrow(new NotPermissionException("estimation:quote:review", "login"));

            mockMvc.perform(post("/estimation/quote/task-1/review")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"approved\":true}"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value(403));

            verifyNoInteractions(quoteService);
        }
    }

    @Test
    void deniedProcessConfirmationReturnsRealHttp403WithoutCallingBusinessService() throws Exception {
        try (var stp = mockStatic(StpUtil.class)) {
            stp.when(() -> StpUtil.checkPermission("estimation:quote:process:confirm"))
                    .thenThrow(new NotPermissionException("estimation:quote:process:confirm", "login"));

            mockMvc.perform(post("/estimation/quote/task-1/scheme/scheme-1/process-confirm"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value(403))
                    .andExpect(jsonPath("$.message").value("您没有访问该资源的权限"));

            verifyNoInteractions(quoteService);
        }
    }

    @Test
    void allowedProcessConfirmationCallsBusinessServiceAndReturnsSuccess() throws Exception {
        try (var stp = mockStatic(StpUtil.class)) {
            stp.when(StpUtil::getLoginIdAsString).thenReturn("process-1");

            mockMvc.perform(post("/estimation/quote/task-1/scheme/scheme-1/process-confirm"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0))
                    .andExpect(jsonPath("$.message").value("success"));

            stp.verify(() -> StpUtil.checkPermission("estimation:quote:process:confirm"));
        }

        verify(quoteService).confirmProcess("task-1", "scheme-1", "process-1");
    }

    @Test
    void allowedCreateRequestBindsJsonAndReturnsCreatedTaskId() throws Exception {
        when(quoteService.create(any(QuoteCreateDto.class))).thenReturn("task-1");

        try (var ignored = mockStatic(StpUtil.class)) {
            mockMvc.perform(post("/estimation/quote")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"quantity\":10,\"quoteType\":\"PROCESSING_ONLY\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data").value("task-1"));
        }

        verify(quoteService).create(any(QuoteCreateDto.class));
    }

    @Test
    void addPermissionCanUseOnlyTheScopedCreationCompensationEndpoint() throws Exception {
        try (var stp = mockStatic(StpUtil.class)) {
            when(StpUtil.getLoginIdAsString()).thenReturn("operator-1");

            mockMvc.perform(delete("/estimation/quote/task-1/creation-draft"))
                    .andExpect(status().isOk());

            stp.verify(() -> StpUtil.checkPermission("estimation:quote:add"));
        }

        verify(quoteService).deleteCreationDraft("task-1", "operator-1");
    }
}
