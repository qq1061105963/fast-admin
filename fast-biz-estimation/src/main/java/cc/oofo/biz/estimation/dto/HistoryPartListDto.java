package cc.oofo.biz.estimation.dto;

import java.math.BigDecimal;

import cc.oofo.biz.estimation.entity.HistoryPart;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class HistoryPartListDto {
    private String id;
    private String partNo;
    private String drawingRevision;
    private String partName;
    private String category;
    private String materialCode;
    private String dimensions;
    private String sourceNo;
    private BigDecimal historicalPrice;
    private Boolean enabled;
    private boolean hasDrawing;

    public static HistoryPartListDto from(HistoryPart part) {
        return HistoryPartListDto.builder()
                .id(part.getId())
                .partNo(part.getPartNo())
                .drawingRevision(part.getDrawingRevision())
                .partName(part.getPartName())
                .category(part.getCategory())
                .materialCode(part.getMaterialCode())
                .dimensions(part.getDimensions())
                .sourceNo(part.getSourceNo())
                .historicalPrice(part.getHistoricalPrice())
                .enabled(part.getEnabled())
                .hasDrawing(part.getDrawingFileId() != null && !part.getDrawingFileId().isBlank())
                .build();
    }
}
