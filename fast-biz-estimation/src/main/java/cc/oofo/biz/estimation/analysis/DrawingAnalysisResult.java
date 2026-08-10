package cc.oofo.biz.estimation.analysis;

import java.math.BigDecimal;
import java.util.Map;
import java.util.List;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class DrawingAnalysisResult {
    private String partNo;
    private String drawingRevision;
    private String partName;
    private String materialCode;
    private String materialName;
    private String dimensions;
    private String toleranceRequirements;
    private String surfaceRoughness;
    private String surfaceTreatment;
    private String structureFeatures;
    private String technicalRequirements;
    private String extractedText;
    private Integer pageCount;
    private BigDecimal confidence;
    private Map<String, BigDecimal> fieldConfidences;
    private Map<String, String> fieldSources;
    private Map<String, FieldEvidence> fieldEvidence;
    private OcrRuntimeStatus ocrStatus;
    private List<OcrPageResult> ocrPages;
    private boolean requiresConfirmation;

    public record FieldEvidence(Integer pageNumber, Integer startOffset, Integer endOffset, String matchedText) {
    }
}
