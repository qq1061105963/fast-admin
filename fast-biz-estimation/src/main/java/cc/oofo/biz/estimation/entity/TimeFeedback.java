package cc.oofo.biz.estimation.entity;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.baomidou.mybatisplus.annotation.TableName;

import cc.oofo.framework.core.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_est_time_feedback")
public class TimeFeedback extends BaseEntity<TimeFeedback> {
    private String taskId;
    private String schemeId;
    private String stepId;
    private Integer seqNo;
    private String processName;
    private Integer completedQuantity;
    private BigDecimal predictedRunMinutesPerPiece;
    private BigDecimal predictedRunTotalMinutes;
    private BigDecimal predictedSetupMinutes;
    private BigDecimal actualRunTotalMinutes;
    private BigDecimal actualSetupMinutes;
    private BigDecimal runErrorRate;
    private BigDecimal setupErrorRate;
    private LocalDate occurredAt;
    private String operatorId;
    private String remark;
}
