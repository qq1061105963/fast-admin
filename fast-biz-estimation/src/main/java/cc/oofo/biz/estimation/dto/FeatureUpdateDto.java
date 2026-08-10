package cc.oofo.biz.estimation.dto;

import java.math.BigDecimal;

import lombok.Data;

@Data
public class FeatureUpdateDto {
    private String partNo;
    private String drawingRevision;
    private String partName;
    private String category;
    private String materialCode;
    private String materialName;
    private String dimensions;
    private String toleranceRequirements;
    private String surfaceRoughness;
    private String surfaceTreatment;
    private String structureFeatures;
    private String technicalRequirements;
    private BigDecimal materialCost;
    private BigDecimal blankWeightKg;
    private BigDecimal materialLossCoefficient;
}
