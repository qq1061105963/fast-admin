package cc.oofo.biz.estimation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import cc.oofo.biz.estimation.entity.HistoryPart;
import cc.oofo.biz.estimation.mapper.HistoryPartMapper;
import cc.oofo.framework.exception.BizException;
import cc.oofo.system.file.entity.SysFile;
import cc.oofo.system.file.service.SysFileService;

class HistoryDrawingServiceTest {
    private SysFileService fileService;
    private HistoryPartMapper historyPartMapper;
    private EstimationFileReferenceChecker fileReferenceChecker;
    private EstimationFileCleanupService fileCleanupService;
    private HistoryDrawingService service;

    @BeforeEach
    void setUp() {
        fileService = mock(SysFileService.class);
        historyPartMapper = mock(HistoryPartMapper.class);
        fileReferenceChecker = mock(EstimationFileReferenceChecker.class);
        fileCleanupService = mock(EstimationFileCleanupService.class);
        service = new HistoryDrawingService(fileService, historyPartMapper, fileReferenceChecker,
                fileCleanupService);
    }

    @Test
    void attachesValidatedJpegAndDeletesReplacedFileAfterReferencesAreGone() {
        HistoryPart history = historyPart("history-1", "old-drawing");
        SysFile upload = upload("new-drawing", "history-1", "jpg", "image/jpeg");
        when(historyPartMapper.selectById("history-1")).thenReturn(history);
        when(fileService.getById("new-drawing")).thenReturn(upload);
        when(fileService.download("new-drawing"))
                .thenReturn(new ByteArrayInputStream(new byte[] { (byte) 0xff, (byte) 0xd8, (byte) 0xff }));
        when(fileReferenceChecker.checkReference("old-drawing")).thenReturn(Optional.empty());

        service.attach("history-1", "new-drawing");

        assertThat(history.getDrawingFileId()).isEqualTo("new-drawing");
        verify(historyPartMapper).updateById(history);
        verify(fileCleanupService).deleteAfterCommit("old-drawing");
    }

    @Test
    void rejectsRenamedImageWithInvalidSignature() {
        HistoryPart history = historyPart("history-1", null);
        SysFile upload = upload("drawing-1", "history-1", "png", "image/png");
        when(historyPartMapper.selectById("history-1")).thenReturn(history);
        when(fileService.getById("drawing-1")).thenReturn(upload);
        when(fileService.download("drawing-1"))
                .thenReturn(new ByteArrayInputStream("plain text".getBytes()));

        assertThatThrownBy(() -> service.attach("history-1", "drawing-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("文件头与历史图纸格式不匹配");
    }

    @Test
    void rejectsMimeTypeThatDoesNotMatchTheExtension() {
        HistoryPart history = historyPart("history-1", null);
        SysFile upload = upload("drawing-1", "history-1", "jpg", "image/png");
        when(historyPartMapper.selectById("history-1")).thenReturn(history);
        when(fileService.getById("drawing-1")).thenReturn(upload);

        assertThatThrownBy(() -> service.attach("history-1", "drawing-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("文件MIME类型与历史图纸格式不匹配");
    }

    @Test
    void rejectsMissingMimeTypeBeforeReadingFile() {
        HistoryPart history = historyPart("history-1", null);
        SysFile upload = upload("drawing-1", "history-1", "pdf", null);
        when(historyPartMapper.selectById("history-1")).thenReturn(history);
        when(fileService.getById("drawing-1")).thenReturn(upload);

        assertThatThrownBy(() -> service.attach("history-1", "drawing-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("文件MIME类型与历史图纸格式不匹配");
        verify(fileService, never()).download("drawing-1");
    }

    @Test
    void detachesCurrentDrawingAndDeletesItWhenUnreferenced() {
        HistoryPart history = historyPart("history-1", "drawing-1");
        when(historyPartMapper.selectById("history-1")).thenReturn(history);
        when(fileReferenceChecker.checkReference("drawing-1")).thenReturn(Optional.empty());

        service.detach("history-1");

        assertThat(history.getDrawingFileId()).isNull();
        verify(historyPartMapper).update(any(), any());
        verify(fileCleanupService).deleteAfterCommit("drawing-1");
    }

    @Test
    void refusesToCleanFileStillReferencedByHistoryData() {
        HistoryPart history = historyPart("history-1", null);
        SysFile upload = upload("drawing-1", "history-1", "pdf", "application/pdf");
        when(historyPartMapper.selectById("history-1")).thenReturn(history);
        when(fileService.getById("drawing-1")).thenReturn(upload);
        when(fileReferenceChecker.checkReference("drawing-1"))
                .thenReturn(Optional.of("文件仍被引用"));

        assertThatThrownBy(() -> service.deleteUnattached("history-1", "drawing-1"))
                .isInstanceOf(BizException.class)
                .hasMessage("文件已被业务引用，不能作为未关联文件清理");
    }

    private static HistoryPart historyPart(String id, String drawingFileId) {
        HistoryPart history = new HistoryPart();
        history.setId(id);
        history.setDrawingFileId(drawingFileId);
        return history;
    }

    private static SysFile upload(String id, String historyId, String ext, String contentType) {
        SysFile file = new SysFile();
        file.setId(id);
        file.setBizType(HistoryDrawingService.DRAWING_BIZ_TYPE);
        file.setBizId(historyId);
        file.setExt(ext);
        file.setContentType(contentType);
        file.setSize(1024L);
        return file;
    }
}
