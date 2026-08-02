package cc.oofo.biz.feedback.entity;

import lombok.Data;

/** 提交反馈参数。 */
@Data
public class FeedbackSendDto {

    private String contactName;
    private String contactPhone;
    private String content;
}
