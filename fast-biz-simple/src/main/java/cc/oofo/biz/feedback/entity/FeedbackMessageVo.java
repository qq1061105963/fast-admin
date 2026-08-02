package cc.oofo.biz.feedback.entity;

import java.sql.Timestamp;

import lombok.Data;

/** 反馈会话消息。 */
@Data
public class FeedbackMessageVo {

    private String id;
    private String senderOrgId;
    private String senderOrgName;
    private String contactName;
    private String contactPhone;
    private String content;
    private Timestamp createdAt;
    private Timestamp readAt;
    private Boolean own;
}
