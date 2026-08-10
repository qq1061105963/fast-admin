package cc.oofo.biz.estimation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import cc.oofo.biz.estimation.entity.HistoryPart;
import cc.oofo.biz.estimation.entity.QuoteTask;
import cc.oofo.biz.estimation.mapper.HistoryPartMapper;
import cc.oofo.biz.estimation.mapper.QuoteTaskMapper;
import cc.oofo.framework.exception.BizException;
import cn.dev33.satoken.stp.StpUtil;

class EstimationFileUploadPolicyTest {

    private final QuoteTaskMapper quoteTaskMapper = mock(QuoteTaskMapper.class);
    private final HistoryPartMapper historyPartMapper = mock(HistoryPartMapper.class);
    private final EstimationFileUploadPolicy policy =
            new EstimationFileUploadPolicy(quoteTaskMapper, historyPartMapper);

    @Test
    void quotePermissionCanOnlyUploadOwnedPdfMetadata() {
        var file = new MockMultipartFile("file", "drawing.pdf", "application/pdf",
                "%PDF-1.7\n".getBytes(StandardCharsets.US_ASCII));
        when(quoteTaskMapper.selectById("task-1")).thenReturn(new QuoteTask());

        try (var stp = mockStatic(StpUtil.class)) {
            policy.check(file, QuoteService.DRAWING_BIZ_TYPE, "task-1");

            stp.verify(() -> StpUtil.checkPermission("estimation:quote:add"));
        }
    }

    @Test
    void quoteUploadRejectsMissingTaskIdBeforeStorage() {
        var file = new MockMultipartFile("file", "drawing.pdf", "application/pdf",
                "%PDF-1.7\n".getBytes(StandardCharsets.US_ASCII));

        try (var ignored = mockStatic(StpUtil.class)) {
            assertThatThrownBy(() -> policy.check(file, QuoteService.DRAWING_BIZ_TYPE, null))
                    .isInstanceOf(BizException.class)
                    .hasMessage("测算任务ID不能为空");
        }
    }

    @Test
    void quoteUploadRejectsUnknownTaskBeforeStorage() {
        var file = new MockMultipartFile("file", "drawing.pdf", "application/pdf",
                "%PDF-1.7\n".getBytes(StandardCharsets.US_ASCII));

        try (var ignored = mockStatic(StpUtil.class)) {
            assertThatThrownBy(() -> policy.check(file, QuoteService.DRAWING_BIZ_TYPE, "missing-task"))
                    .isInstanceOf(BizException.class)
                    .hasMessage("测算任务不存在");
        }
    }

    @Test
    void historyDrawingUploadRejectsUnknownPartBeforeStorage() {
        var file = new MockMultipartFile("file", "drawing.pdf", "application/pdf",
                "%PDF-1.7\n".getBytes(StandardCharsets.US_ASCII));

        try (var ignored = mockStatic(StpUtil.class)) {
            assertThatThrownBy(() -> policy.check(file, HistoryDrawingService.DRAWING_BIZ_TYPE, "missing-part"))
                    .isInstanceOf(BizException.class)
                    .hasMessage("历史零件不存在");
        }
    }

    @Test
    void historyDrawingUploadAcceptsAnExistingPart() {
        var file = new MockMultipartFile("file", "drawing.pdf", "application/pdf",
                "%PDF-1.7\n".getBytes(StandardCharsets.US_ASCII));
        when(historyPartMapper.selectById("part-1")).thenReturn(new HistoryPart());

        try (var stp = mockStatic(StpUtil.class)) {
            policy.check(file, HistoryDrawingService.DRAWING_BIZ_TYPE, "part-1");

            stp.verify(() -> StpUtil.checkPermission("estimation:history:manage"));
        }
    }

    @Test
    void historyImportRejectsAFileThatOnlyUsesTheXlsxExtension() {
        var file = new MockMultipartFile("file", "history.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "not-a-zip".getBytes(StandardCharsets.US_ASCII));

        try (var ignored = mockStatic(StpUtil.class)) {
            assertThatThrownBy(() -> policy.check(file, HistoryImportService.IMPORT_BIZ_TYPE, null))
                    .isInstanceOf(BizException.class)
                    .hasMessage("文件头与扩展名不匹配");
        }
    }

    @Test
    void unrelatedBusinessTypesAreNotClaimedByEstimation() {
        assertThat(policy.supports("machining_quote_drawing")).isTrue();
        assertThat(policy.supports("machining_history_import")).isTrue();
        assertThat(policy.supports("machining_history_drawing")).isTrue();
        assertThat(policy.supports("ai_knowledge_document")).isFalse();
    }
}
