package cc.oofo.biz.estimation.entity;

import com.baomidou.mybatisplus.annotation.TableName;

import cc.oofo.framework.core.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_est_review_log")
public class ReviewLog extends BaseEntity<ReviewLog> {
    private String taskId;
    private String action;
    private String fromStatus;
    private String toStatus;
    private String operatorId;
    private String comment;
    private String snapshot;
}
