package cc.oofo.biz.estimation.entity;

import java.math.BigDecimal;

import com.baomidou.mybatisplus.annotation.TableName;

import cc.oofo.framework.core.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_est_similar_candidate")
public class SimilarCandidate extends BaseEntity<SimilarCandidate> {
    private String taskId;
    private String historyPartId;
    private Integer rankNo;
    private BigDecimal score;
    private String reasonSnapshot;
    private Boolean selected;
}
