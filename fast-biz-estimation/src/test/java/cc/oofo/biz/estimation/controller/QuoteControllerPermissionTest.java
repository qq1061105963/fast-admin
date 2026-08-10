package cc.oofo.biz.estimation.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.http.MediaType;

import java.io.ByteArrayInputStream;

import cc.oofo.biz.estimation.dto.ReviewDto;
import cc.oofo.biz.estimation.dto.TimeFeedbackSaveDto;
import cc.oofo.biz.estimation.analysis.OcrRuntimeStatus;
import cc.oofo.framework.exception.BizException;
import cc.oofo.biz.estimation.service.QuoteAnalysisService;
import cc.oofo.biz.estimation.service.QuoteService;
import cc.oofo.biz.estimation.service.TimeFeedbackService;
import cc.oofo.system.file.service.SysFileService;
import cc.oofo.system.file.entity.SysFile;
import cn.dev33.satoken.stp.StpUtil;

class QuoteControllerPermissionTest {

    @Test
    void estimatorCanSubmitAndWithdrawWithoutReviewPermission() {
        QuoteService quoteService = mock(QuoteService.class);
        QuoteController controller = controller(quoteService);

        try (var stp = mockStatic(StpUtil.class)) {
            when(StpUtil.getLoginIdAsString()).thenReturn("operator-1");

            controller.submit("task-1");
            controller.withdraw("task-1");

            stp.verify(() -> StpUtil.checkPermission("estimation:quote:edit"), times(2));
            verify(quoteService).submit("task-1", "operator-1");
            verify(quoteService).withdraw("task-1", "operator-1");
        }
    }

    @Test
    void archiveAndCopyVersionPassCurrentOperatorToBusinessTimeline() {
        QuoteService quoteService = mock(QuoteService.class);
        QuoteController controller = controller(quoteService);

        try (var stp = mockStatic(StpUtil.class)) {
            when(StpUtil.getLoginIdAsString()).thenReturn("operator-1");

            controller.archiveHistory("task-1");
            controller.copyVersion("task-1");

            stp.verify(() -> StpUtil.checkPermission("estimation:history:manage"));
            stp.verify(() -> StpUtil.checkPermission("estimation:quote:add"));
            verify(quoteService).archiveHistory("task-1", "operator-1");
            verify(quoteService).copyVersion("task-1", "operator-1");
        }
    }

    @Test
    void reviewStillRequiresReviewerPermission() {
        QuoteService quoteService = mock(QuoteService.class);
        QuoteController controller = controller(quoteService);
        ReviewDto dto = new ReviewDto();
        dto.setApproved(true);

        try (var stp = mockStatic(StpUtil.class)) {
            when(StpUtil.getLoginIdAsString()).thenReturn("reviewer-1");

            controller.review("task-1", dto);

            stp.verify(() -> StpUtil.checkPermission("estimation:quote:review"));
            verify(quoteService).review("task-1", dto, "reviewer-1");
        }
    }

    @Test
    void schemeQueryRequiresQuoteListPermission() {
        QuoteService quoteService = mock(QuoteService.class);
        QuoteController controller = controller(quoteService);

        try (var stp = mockStatic(StpUtil.class)) {
            controller.schemes("task-1");

            stp.verify(() -> StpUtil.checkPermission("estimation:quote:list"));
            verify(quoteService).schemes("task-1");
        }
    }

    @Test
    void quotePermissionCanCleanOnlyThroughScopedBusinessEndpoint() {
        QuoteService quoteService = mock(QuoteService.class);
        QuoteController controller = controller(quoteService);

        try (var stp = mockStatic(StpUtil.class)) {
            controller.deleteUnattachedDrawing("task-1", "file-1");

            stp.verify(() -> StpUtil.checkPermission("estimation:quote:add"));
            verify(quoteService).deleteUnattachedDrawing("task-1", "file-1");
        }
    }

    @Test
    void quoteAddPermissionCanCompensateOnlyItsOwnNewTask() {
        QuoteService quoteService = mock(QuoteService.class);
        QuoteController controller = controller(quoteService);

        try (var stp = mockStatic(StpUtil.class)) {
            when(StpUtil.getLoginIdAsString()).thenReturn("operator-1");

            controller.deleteCreationDraft("task-1");

            stp.verify(() -> StpUtil.checkPermission("estimation:quote:add"));
            verify(quoteService).deleteCreationDraft("task-1", "operator-1");
        }
    }

    @Test
    void rejectedAnalysisDispatchRestoresTaskToRetryableState() {
        QuoteService quoteService = mock(QuoteService.class);
        QuoteAnalysisService analysisService = mock(QuoteAnalysisService.class);
        QuoteController controller = new QuoteController(
                quoteService, analysisService, mock(SysFileService.class),
                mock(TimeFeedbackService.class));
        doThrow(new TaskRejectedException("queue full"))
                .when(analysisService).analyzeAsync("task-1", 3);

        try (var stp = mockStatic(StpUtil.class)) {
            when(StpUtil.getLoginIdAsString()).thenReturn("operator-1");
            when(quoteService.markAnalyzing("task-1", "operator-1")).thenReturn(3);

            assertThatThrownBy(() -> controller.analyze("task-1"))
                    .isInstanceOf(BizException.class)
                    .hasMessage("图纸分析任务繁忙，请稍后重试");

            verify(quoteService).cancelAnalysis("task-1", "operator-1");
        }
    }

    @Test
    void drawingPagePreviewRequiresQuoteListPermission() {
        QuoteService quoteService = mock(QuoteService.class);
        SysFileService fileService = mock(SysFileService.class);
        QuoteController controller = new QuoteController(
                quoteService, mock(QuoteAnalysisService.class), fileService,
                mock(TimeFeedbackService.class));
        SysFile file = new SysFile();
        file.setId("preview-1");
        when(quoteService.drawingPreviewFile("task-1", 1)).thenReturn(file);
        when(fileService.download("preview-1")).thenReturn(new ByteArrayInputStream(new byte[] { 1 }));

        try (var stp = mockStatic(StpUtil.class)) {
            controller.drawingPreview("task-1", 1);

            stp.verify(() -> StpUtil.checkPermission("estimation:quote:list"));
            verify(quoteService).drawingPreviewFile("task-1", 1);
        }
    }

    @Test
    void candidateDrawingRequiresOriginalDrawingDownloadPermission() {
        QuoteService quoteService = mock(QuoteService.class);
        SysFileService fileService = mock(SysFileService.class);
        QuoteController controller = new QuoteController(
                quoteService, mock(QuoteAnalysisService.class), fileService,
                mock(TimeFeedbackService.class));
        SysFile file = new SysFile();
        file.setId("history-drawing-1");
        file.setContentType("image/png");
        when(quoteService.candidateDrawingFile("task-1", "candidate-1")).thenReturn(file);
        when(fileService.download("history-drawing-1"))
                .thenReturn(new ByteArrayInputStream(new byte[] { 1 }));

        try (var stp = mockStatic(StpUtil.class)) {
            var response = controller.candidateDrawing("task-1", "candidate-1");

            stp.verify(() -> StpUtil.checkPermission("estimation:quote:drawing:download"));
            verify(quoteService).candidateDrawingFile("task-1", "candidate-1");
            assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.IMAGE_PNG);
            assertThat(response.getHeaders().getCacheControl()).isEqualTo("no-store");
            assertThat(response.getHeaders().getFirst("Content-Disposition"))
                    .contains("history-drawing");
        }
    }

    @Test
    void originalDrawingRequiresIndependentDownloadPermission() {
        QuoteService quoteService = mock(QuoteService.class);
        SysFileService fileService = mock(SysFileService.class);
        QuoteController controller = new QuoteController(
                quoteService, mock(QuoteAnalysisService.class), fileService,
                mock(TimeFeedbackService.class));
        SysFile file = new SysFile();
        file.setId("drawing-1");
        file.setOriginalName("drawing.pdf");
        when(quoteService.drawingFile("task-1")).thenReturn(file);
        when(fileService.download("drawing-1"))
                .thenReturn(new ByteArrayInputStream(new byte[] { 1 }));

        try (var stp = mockStatic(StpUtil.class)) {
            var response = controller.drawing("task-1");

            stp.verify(() -> StpUtil.checkPermission("estimation:quote:drawing:download"));
            verify(quoteService).drawingFile("task-1");
            assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PDF);
            assertThat(response.getHeaders().getCacheControl()).isEqualTo("no-store");
        }
    }

    @Test
    void ocrRuntimeStatusRequiresQuoteListPermission() {
        QuoteService quoteService = mock(QuoteService.class);
        QuoteAnalysisService analysisService = mock(QuoteAnalysisService.class);
        QuoteController controller = new QuoteController(quoteService, analysisService,
                mock(SysFileService.class), mock(TimeFeedbackService.class));
        when(analysisService.ocrStatus()).thenReturn(OcrRuntimeStatus.disabled(
                "tesseract-cli-local", "1.0", java.util.List.of("chi_sim", "eng")));

        try (var stp = mockStatic(StpUtil.class)) {
            controller.ocrStatus();

            stp.verify(() -> StpUtil.checkPermission("estimation:quote:list"));
            verify(analysisService).ocrStatus();
        }
    }

    @Test
    void actualTimeFeedbackRequiresIndependentEditPermission() {
        QuoteService quoteService = mock(QuoteService.class);
        TimeFeedbackService feedbackService = mock(TimeFeedbackService.class);
        QuoteController controller = new QuoteController(quoteService, mock(QuoteAnalysisService.class),
                mock(SysFileService.class), feedbackService);
        TimeFeedbackSaveDto dto = new TimeFeedbackSaveDto();

        try (var stp = mockStatic(StpUtil.class)) {
            when(StpUtil.getLoginIdAsString()).thenReturn("operator-1");

            controller.saveTimeFeedback("task-1", dto);

            stp.verify(() -> StpUtil.checkPermission("estimation:feedback:edit"));
            verify(feedbackService).save("task-1", dto, "operator-1");
        }
    }

    @Test
    void calculationResponseDoesNotExposeInternalSchemeSnapshots() {
        QuoteService quoteService = mock(QuoteService.class);
        QuoteController controller = controller(quoteService);

        try (var stp = mockStatic(StpUtil.class)) {
            when(StpUtil.getLoginIdAsString()).thenReturn("operator-1");

            var response = controller.calculate("scheme-1");

            stp.verify(() -> StpUtil.checkPermission("estimation:quote:edit"));
            verify(quoteService).calculate("scheme-1", "operator-1");
            assertThat(response.getData()).isNull();
        }
    }

    private static QuoteController controller(QuoteService quoteService) {
        return new QuoteController(quoteService, mock(QuoteAnalysisService.class),
                mock(SysFileService.class), mock(TimeFeedbackService.class));
    }
}
