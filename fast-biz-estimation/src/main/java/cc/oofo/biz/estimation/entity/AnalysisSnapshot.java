package cc.oofo.biz.estimation.entity;

import java.math.BigDecimal;

import com.baomidou.mybatisplus.annotation.TableName;

import cc.oofo.framework.core.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_est_analysis_snapshot")
public class AnalysisSnapshot extends BaseEntity<AnalysisSnapshot> {
    private String taskId;
    private String fileId;
    private Integer analysisGeneration;
    private String provider;
    private String providerVersion;
    private String rawResult;
    private String normalizedResult;
    private BigDecimal confidence;
    private String status;
    private String errorMessage;
}
