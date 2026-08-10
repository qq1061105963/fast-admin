package cc.oofo.biz.estimation.dto;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.List;
import java.util.Map;

import cc.oofo.biz.estimation.entity.HistoryStep;
import cc.oofo.biz.estimation.entity.QuoteStep;
import cc.oofo.biz.estimation.entity.QuoteTask;
import cc.oofo.biz.estimation.entity.SimilarCandidate;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class QuoteDetailDto {
    private QuoteTask task;
    private AnalysisInfo latestAnalysis;
    private DrawingFileInfo drawingFile;
    private List<DrawingPreviewInfo> drawingPreviews;
    private List<CandidateDetail> candidates;
    private List<SchemeDetail> schemes;
    private List<ReviewLogInfo> reviewLogs;
    private TimeFeedbackDetailDto timeFeedback;

    @Data
    @Builder
    public static class DrawingFileInfo {
        private String originalName;
        private Long size;
        private String contentType;
        private String ext;
        private String hash;
    }

    @Data
    @Builder
    public static class DrawingPreviewInfo {
        private Integer pageNo;
        private Integer pageCount;
        private Integer width;
        private Integer height;
        private Long size;
        private Integer analysisGeneration;
    }

    @Data
    @Builder
    public static class AnalysisInfo {
        private String id;
        private String provider;
        private String providerVersion;
        private BigDecimal confidence;
        private String status;
        private String errorMessage;
        private Map<String, BigDecimal> fieldConfidences;
        private Map<String, String> fieldSources;
    }

    @Data
    @Builder
    public static class SchemeDetail {
        private SchemeInfo scheme;
        private List<QuoteStep> steps;
    }

    @Data
    @Builder
    public static class SchemeInfo {
        private String id;
        private String schemeType;
        private String sourcePartNo;
        private String sourceDrawingRevision;
        private String sourceNo;
        private String name;
        private String status;
        private BigDecimal totalRunMinutes;
        private BigDecimal totalSetupMinutes;
        private BigDecimal baseProcessAmount;
        private BigDecimal outsourcingAmount;
        private BigDecimal toolingAmount;
        private BigDecimal inspectionAmount;
        private BigDecimal processingAmount;
        private BigDecimal materialAmount;
        private BigDecimal otherAmount;
        private BigDecimal riskAmount;
        private BigDecimal managementAmount;
        private BigDecimal profitAmount;
        private BigDecimal unitUntaxedAmount;
        private BigDecimal untaxedAmount;
        private String ruleVersion;
        private String materialPriceVersion;
    }

    @Data
    @Builder
    public static class CandidateDetail {
        private SimilarCandidate candidate;
        private CandidateHistoryPart historyPart;
        private List<HistoryStep> historySteps;
    }

    @Data
    @Builder
    public static class CandidateHistoryPart {
        private String id;
        private String partNo;
        private String drawingRevision;
        private String partName;
        private String category;
        private String materialCode;
        private String dimensions;
        private String sourceNo;
        private BigDecimal historicalPrice;
        private Boolean hasDrawing;
    }

    @Data
    @Builder
    public static class ReviewLogInfo {
        private String id;
        private String action;
        private String fromStatus;
        private String toStatus;
        private String operatorId;
        private String comment;
        private Timestamp createdAt;
        private Integer analysisGeneration;
    }
}
