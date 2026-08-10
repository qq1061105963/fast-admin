package cc.oofo.biz.estimation.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import cc.oofo.biz.estimation.dto.AttachDrawingDto;
import cc.oofo.biz.estimation.service.HistoryDrawingService;
import cc.oofo.biz.estimation.service.HistoryImportService;
import cc.oofo.biz.estimation.service.MasterDataService;
import cc.oofo.framework.exception.BizException;
import cc.oofo.system.file.entity.SysFile;
import cc.oofo.system.file.service.SysFileService;
import cn.dev33.satoken.stp.StpUtil;

class MasterDataControllerHistoryDrawingTest {

    @Test
    void readingHistoryDrawingAlsoRequiresIndependentOriginalDrawingPermission() {
        HistoryDrawingService drawingService = mock(HistoryDrawingService.class);
        SysFileService fileService = mock(SysFileService.class);
        MasterDataController controller = new MasterDataController(mock(MasterDataService.class),
                mock(HistoryImportService.class), drawingService, fileService);
        AttachDrawingDto dto = new AttachDrawingDto();
        dto.setFileId("drawing-1");
        SysFile file = new SysFile();
        file.setId("drawing-1");
        file.setOriginalName("历史零件图.png");
        file.setExt("png");
        when(drawingService.drawingFile("history-1")).thenReturn(file);
        when(fileService.download("drawing-1")).thenReturn(new ByteArrayInputStream(new byte[] { 1 }));

        try (var stp = mockStatic(StpUtil.class)) {
            controller.attachHistoryDrawing("history-1", dto);
            var response = controller.historyDrawing("history-1");

            stp.verify(() -> StpUtil.checkPermission("estimation:history:manage"),
                    org.mockito.Mockito.times(2));
            stp.verify(() -> StpUtil.checkPermission("estimation:quote:drawing:download"));
            verify(drawingService).attach("history-1", "drawing-1");
            assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.IMAGE_PNG);
            assertThat(response.getHeaders().getCacheControl()).isEqualTo("no-store");
        }
    }

    @Test
    void historyManagerWithoutOriginalDrawingPermissionCannotReadTheFile() {
        HistoryDrawingService drawingService = mock(HistoryDrawingService.class);
        SysFileService fileService = mock(SysFileService.class);
        MasterDataController controller = new MasterDataController(mock(MasterDataService.class),
                mock(HistoryImportService.class), drawingService, fileService);

        try (var stp = mockStatic(StpUtil.class)) {
            stp.when(() -> StpUtil.checkPermission("estimation:quote:drawing:download"))
                    .thenThrow(new BizException("无原图下载权限"));

            assertThatThrownBy(() -> controller.historyDrawing("history-1"))
                    .isInstanceOf(BizException.class)
                    .hasMessage("无原图下载权限");
            verifyNoInteractions(drawingService, fileService);
        }
    }

    @Test
    void readingHistoryDrawingUsesSafeFilenameWhenOriginalNameIsMissing() {
        HistoryDrawingService drawingService = mock(HistoryDrawingService.class);
        SysFileService fileService = mock(SysFileService.class);
        MasterDataController controller = new MasterDataController(mock(MasterDataService.class),
                mock(HistoryImportService.class), drawingService, fileService);
        SysFile file = new SysFile();
        file.setId("drawing-1");
        file.setExt("pdf");
        when(drawingService.drawingFile("history-1")).thenReturn(file);
        when(fileService.download("drawing-1")).thenReturn(new ByteArrayInputStream(new byte[] { 1 }));

        try (var stp = mockStatic(StpUtil.class)) {
            var response = controller.historyDrawing("history-1");

            assertThat(response.getHeaders().getFirst("Content-Disposition"))
                    .contains("history-drawing.pdf");
            assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PDF);
        }
    }

    @Test
    void readingHistoryDrawingRejectsMissingFormatMetadataBeforeDownload() {
        HistoryDrawingService drawingService = mock(HistoryDrawingService.class);
        SysFileService fileService = mock(SysFileService.class);
        MasterDataController controller = new MasterDataController(mock(MasterDataService.class),
                mock(HistoryImportService.class), drawingService, fileService);
        SysFile file = new SysFile();
        file.setId("drawing-1");
        when(drawingService.drawingFile("history-1")).thenReturn(file);

        try (var stp = mockStatic(StpUtil.class)) {
            assertThatThrownBy(() -> controller.historyDrawing("history-1"))
                    .isInstanceOf(BizException.class)
                    .hasMessage("历史零件图纸格式信息缺失");
            verifyNoInteractions(fileService);
        }
    }
}
