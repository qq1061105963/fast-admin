package cc.oofo.biz.estimation.entity;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;

import cc.oofo.biz.estimation.enums.QuoteAnalysisStatus;
import cc.oofo.biz.estimation.enums.QuoteReviewStatus;
import cc.oofo.framework.core.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_est_quote_task")
public class QuoteTask extends BaseEntity<QuoteTask> {
    private String taskNo;
    private String customerName;
    private String projectName;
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
    private Integer quantity;
    private String quoteType;
    private LocalDate quoteDate;
    private LocalDate expectedDeliveryDate;
    @JsonIgnore
    private String drawingFileId;
    private QuoteAnalysisStatus analysisStatus;
    private BigDecimal analysisConfidence;
    private Integer analysisGeneration;
    private QuoteReviewStatus reviewStatus;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String selectedSchemeId;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String selectedSchemeType;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String processConfirmedSchemeId;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String processConfirmedBy;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Timestamp processConfirmedAt;
    @JsonIgnore
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String processConfirmationSnapshotJson;
    private BigDecimal materialCost;
    private BigDecimal blankWeightKg;
    private BigDecimal materialLossCoefficient;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal finalAmount;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal finalUnitAmount;
    private Integer version;
    private String sourceTaskId;
    private String remark;

    @JsonProperty("hasDrawing")
    public boolean hasDrawing() {
        return drawingFileId != null && !drawingFileId.isBlank();
    }
}
