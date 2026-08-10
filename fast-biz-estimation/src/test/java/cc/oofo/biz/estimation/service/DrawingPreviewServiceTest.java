package cc.oofo.biz.estimation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import cc.oofo.biz.estimation.entity.DrawingPreview;
import cc.oofo.biz.estimation.entity.QuoteTask;
import cc.oofo.biz.estimation.enums.QuoteAnalysisStatus;
import cc.oofo.biz.estimation.mapper.DrawingPreviewMapper;
import cc.oofo.biz.estimation.mapper.QuoteTaskMapper;
import cc.oofo.framework.exception.BizException;
import cc.oofo.system.file.entity.SysFile;
import cc.oofo.system.file.service.SysFileService;

@ExtendWith(MockitoExtension.class)
class DrawingPreviewServiceTest {
    @Mock private SysFileService fileService;
    @Mock private DrawingPreviewMapper previewMapper;
    @Mock private QuoteTaskMapper taskMapper;
    @Mock private EstimationFileCleanupService fileCleanupService;
    private DrawingPreviewService service;

    @BeforeEach
    void setUp() {
        service = new DrawingPreviewService(fileService, previewMapper, taskMapper, fileCleanupService);
        QuoteTask task = analyzingTask(3);
        lenient().when(taskMapper.selectById("task-1")).thenReturn(task);
    }

    @Test
    void rendersEveryPdfPageIntoPrivateTrackedPreview() throws Exception {
        when(previewMapper.selectList(any())).thenReturn(List.of());
        when(fileService.download("drawing-1")).thenReturn(new ByteArrayInputStream(pdf(2)));
        AtomicInteger fileSequence = new AtomicInteger();
        when(fileService.upload(any(byte[].class), any(), any(), any(), any())).thenAnswer(invocation -> {
            SysFile file = new SysFile();
            file.setId("preview-" + fileSequence.incrementAndGet());
            file.setSize((long) ((byte[]) invocation.getArgument(0)).length);
            return file;
        });
        ArgumentCaptor<DrawingPreview> previewCaptor = ArgumentCaptor.forClass(DrawingPreview.class);

        service.ensurePreviews("task-1", "drawing-1", 3);

        verify(fileService, times(2)).upload(any(byte[].class), any(),
                org.mockito.ArgumentMatchers.eq("image/jpeg"),
                org.mockito.ArgumentMatchers.eq(DrawingPreviewService.PREVIEW_BIZ_TYPE),
                org.mockito.ArgumentMatchers.eq("task-1"));
        verify(previewMapper, times(2)).insert(previewCaptor.capture());
        assertThat(previewCaptor.getAllValues()).extracting(DrawingPreview::getPageNo)
                .containsExactly(1, 2);
        assertThat(previewCaptor.getAllValues()).extracting(DrawingPreview::getPageCount)
                .containsOnly(2);
        assertThat(previewCaptor.getAllValues()).extracting(DrawingPreview::getSourceFileId)
                .containsOnly("drawing-1");
        assertThat(previewCaptor.getAllValues()).extracting(DrawingPreview::getAnalysisGeneration)
                .containsOnly(3);
        assertThat(previewCaptor.getAllValues()).allSatisfy(preview -> {
            assertThat(preview.getWidth()).isPositive();
            assertThat(preview.getHeight()).isPositive();
            assertThat(preview.getSize()).isPositive();
        });
    }

    @Test
    void reusesCompletePreviewsForTheSameSourcePdf() {
        DrawingPreview first = preview(1, 2);
        DrawingPreview second = preview(2, 2);
        when(previewMapper.selectList(any())).thenReturn(List.of(first, second));

        List<DrawingPreview> result = service.ensurePreviews("task-1", "drawing-1", 4);

        assertThat(result).containsExactly(first, second);
        verify(fileService, never()).download(any());
        verify(fileService, never()).upload(any(byte[].class), any(), any(), any(), any());
    }

    @Test
    void rejectsPdfBeyondTheBoundedPageLimitWithoutCreatingFiles() throws Exception {
        when(previewMapper.selectList(any())).thenReturn(List.of());
        when(taskMapper.selectById("task-1")).thenReturn(analyzingTask(1));
        when(fileService.download("drawing-1"))
                .thenReturn(new ByteArrayInputStream(pdf(DrawingPreviewService.MAX_PAGE_COUNT + 1)));

        assertThatThrownBy(() -> service.ensurePreviews("task-1", "drawing-1", 1))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("页数不能超过");

        verify(fileService, never()).upload(any(byte[].class), any(), any(), any(), any());
    }

    @Test
    void removesAlreadyUploadedPagesWhenLaterPageUploadFails() throws Exception {
        when(previewMapper.selectList(any())).thenReturn(List.of());
        when(taskMapper.selectById("task-1")).thenReturn(analyzingTask(1));
        when(fileService.download("drawing-1")).thenReturn(new ByteArrayInputStream(pdf(2)));
        SysFile first = new SysFile();
        first.setId("preview-1");
        AtomicInteger sequence = new AtomicInteger();
        when(fileService.upload(any(byte[].class), any(), any(), any(), any())).thenAnswer(invocation -> {
            if (sequence.incrementAndGet() == 1) return first;
            throw new BizException("存储不可用");
        });
        when(fileService.getById("preview-1")).thenReturn(first);

        assertThatThrownBy(() -> service.ensurePreviews("task-1", "drawing-1", 1))
                .isInstanceOf(BizException.class)
                .hasMessage("存储不可用");

        verify(previewMapper, never()).delete(any());
        verify(fileService).del("preview-1");
        verify(fileCleanupService, never()).deleteAfterCommit("preview-1");
        verify(previewMapper, never()).insert(any(DrawingPreview.class));
    }

    @Test
    void removesGeneratedFilesWhenTheAnalysisGenerationChangesBeforePublishing() throws Exception {
        when(previewMapper.selectList(any())).thenReturn(List.of());
        when(taskMapper.selectById("task-1"))
                .thenReturn(analyzingTask(1), analyzingTask(2));
        when(fileService.download("drawing-1")).thenReturn(new ByteArrayInputStream(pdf(1)));
        SysFile uploaded = new SysFile();
        uploaded.setId("preview-1");
        when(fileService.upload(any(byte[].class), any(), any(), any(), any())).thenReturn(uploaded);
        when(fileService.getById("preview-1")).thenReturn(uploaded);

        assertThatThrownBy(() -> service.ensurePreviews("task-1", "drawing-1", 1))
                .isInstanceOf(BizException.class)
                .hasMessage("图纸分析已取消、重试或图纸已替换");

        verify(previewMapper, never()).insert(any(DrawingPreview.class));
        verify(fileService).del("preview-1");
        verify(fileCleanupService, never()).deleteAfterCommit("preview-1");
    }

    @Test
    void clearsExistingPreviewFilesThroughTransactionAwareCleanup() {
        DrawingPreview preview = preview(1, 1);
        preview.setPreviewFileId("preview-1");
        when(previewMapper.selectList(any())).thenReturn(List.of(preview));
        when(fileService.getById("preview-1")).thenReturn(new SysFile());

        service.clearTaskPreviews("task-1");

        verify(previewMapper).delete(any());
        verify(fileCleanupService).deleteAfterCommit("preview-1");
        verify(fileService, never()).del("preview-1");
    }

    private static DrawingPreview preview(int pageNo, int pageCount) {
        DrawingPreview preview = new DrawingPreview();
        preview.setTaskId("task-1");
        preview.setSourceFileId("drawing-1");
        preview.setPageNo(pageNo);
        preview.setPageCount(pageCount);
        return preview;
    }

    private static QuoteTask analyzingTask(int generation) {
        QuoteTask task = new QuoteTask();
        task.setId("task-1");
        task.setDrawingFileId("drawing-1");
        task.setAnalysisStatus(QuoteAnalysisStatus.ANALYZING);
        task.setAnalysisGeneration(generation);
        return task;
    }

    private static byte[] pdf(int pageCount) throws Exception {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            for (int i = 0; i < pageCount; i++) document.addPage(new PDPage());
            document.save(output);
            return output.toByteArray();
        }
    }
}
