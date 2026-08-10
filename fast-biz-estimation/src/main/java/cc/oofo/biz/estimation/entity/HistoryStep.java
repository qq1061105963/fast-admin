package cc.oofo.biz.estimation.entity;

import java.math.BigDecimal;

import com.baomidou.mybatisplus.annotation.TableName;

import cc.oofo.framework.core.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_est_history_step")
public class HistoryStep extends BaseEntity<HistoryStep> {
    private String historyPartId;
    private Integer seqNo;
    private String processName;
    private String machineClass;
    private String equipmentCode;
    private BigDecimal runMinutes;
    private BigDecimal setupMinutes;
    private BigDecimal historicalUnitPrice;
}
