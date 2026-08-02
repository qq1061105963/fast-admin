package cc.oofo.biz.feedback.entity;

import java.sql.Timestamp;

import lombok.Data;

/** 向当前检定支持机构反馈过的单位摘要。 */
@Data
public class FeedbackSenderVo {

    private String orgId;
    private String orgName;
    private String latestContent;
    private Timestamp latestAt;
    private Long unreadCount;
}
