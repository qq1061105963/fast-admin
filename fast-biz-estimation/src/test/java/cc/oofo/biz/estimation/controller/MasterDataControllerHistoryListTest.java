package cc.oofo.biz.estimation.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;

import cc.oofo.biz.estimation.dto.HistoryPartListDto;
import cc.oofo.biz.estimation.dto.MasterQuery;
import cc.oofo.biz.estimation.entity.HistoryPart;
import cc.oofo.biz.estimation.service.HistoryDrawingService;
import cc.oofo.biz.estimation.service.HistoryImportService;
import cc.oofo.biz.estimation.service.MasterDataService;
import cc.oofo.system.file.service.SysFileService;
import cn.dev33.satoken.stp.StpUtil;

class MasterDataControllerHistoryListTest {

    @Test
    void historyPageReturnsOnlyTheSafeEditableProjection() throws Exception {
        MasterDataService service = mock(MasterDataService.class);
        MasterQuery query = new MasterQuery();
        HistoryPart part = historyPart();
        Page<HistoryPart> page = new Page<>(1, 20, 1);
        page.setRecords(List.of(part));
        when(service.pageHistory(query)).thenReturn(page);
        MasterDataController controller = controller(service);

        try (var stp = mockStatic(StpUtil.class)) {
            var response = controller.history(query);

            stp.verify(() -> StpUtil.checkPermission("estimation:history:manage"));
            verify(service).pageHistory(query);
            var data = (Map<?, ?>) response.getData();
            var items = (List<?>) data.get("items");
            assertThat(items).hasSize(1);
            assertThat(items.get(0)).isInstanceOf(HistoryPartListDto.class);
            HistoryPartListDto row = (HistoryPartListDto) items.get(0);
            assertThat(row.getId()).isEqualTo("history-1");
            assertThat(row.getPartNo()).isEqualTo("P-100");
            assertThat(row.isHasDrawing()).isTrue();

            String json = new ObjectMapper().writeValueAsString(response);
            assertThat(json).contains("\"hasDrawing\":true", "\"sourceNo\":\"ORDER-1\"");
            assertThat(json).doesNotContain("drawingFileId", "sourceFileId", "sourceTaskId",
                    "drawing-secret", "source-file-secret", "source-task-secret");
        }
    }

    private static HistoryPart historyPart() {
        HistoryPart part = new HistoryPart();
        part.setId("history-1");
        part.setPartNo("P-100");
        part.setDrawingRevision("A");
        part.setPartName("轴套");
        part.setCategory("车削件");
        part.setMaterialCode("45#");
        part.setDimensions("100x50");
        part.setSourceNo("ORDER-1");
        part.setHistoricalPrice(new BigDecimal("12.34"));
        part.setEnabled(true);
        part.setDrawingFileId("drawing-secret");
        part.setSourceFileId("source-file-secret");
        part.setSourceTaskId("source-task-secret");
        return part;
    }

    private static MasterDataController controller(MasterDataService service) {
        return new MasterDataController(service, mock(HistoryImportService.class),
                mock(HistoryDrawingService.class), mock(SysFileService.class));
    }
}
