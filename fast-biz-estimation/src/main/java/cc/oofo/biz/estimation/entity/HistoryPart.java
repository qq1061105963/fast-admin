package cc.oofo.biz.estimation.entity;

import java.math.BigDecimal;

import com.baomidou.mybatisplus.annotation.TableName;

import cc.oofo.framework.core.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_est_history_part")
public class HistoryPart extends BaseEntity<HistoryPart> {
    private String partNo;
    private String drawingRevision;
    private String partName;
    private String category;
    private String materialCode;
    private String dimensions;
    private String drawingFileId;
    private String sourceNo;
    private String sourceFileId;
    private String sourceTaskId;
    private BigDecimal historicalPrice;
    private Boolean enabled;
}
