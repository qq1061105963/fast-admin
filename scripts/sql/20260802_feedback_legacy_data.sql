-- 可选的一次性历史反馈迁移：要求老库 btjds 与新库 btqjxt 位于同一 MySQL 实例。
-- 通过单位信用代码和用户登录名映射新主键；富文本转成纯文本，避免历史 HTML 被直接执行。

INSERT IGNORE INTO btqjxt.biz_feedback_message
    (id, sender_org_id, sender_user_id, recipient_org_id, reply_to_id,
     contact_name, contact_phone, content, read_at, created_at, is_deleted)
SELECT
    CONCAT('legacyFeedback', LPAD(mb.id, 13, '0')),
    new_sender.id,
    new_user.id,
    new_recipient.id,
    CASE WHEN mb.reply_to_id IS NULL THEN NULL
         ELSE CONCAT('legacyFeedback', LPAD(mb.reply_to_id, 13, '0')) END,
    mb.contacts,
    mb.phone,
    TRIM(
        REPLACE(REPLACE(REPLACE(REPLACE(
            REGEXP_REPLACE(
                REPLACE(REPLACE(mb.message_content, '<br/>', CHAR(10)), '</p>', CHAR(10)),
                '<[^>]*>', ''
            ), '&nbsp;', ' '), '&amp;', '&'), '&lt;', '<'), '&gt;', '>')
    ),
    mb.readtime,
    mb.createtime,
    0
FROM btjds.message_board mb
JOIN btjds.t_org old_sender ON old_sender.OrgID=mb.message_org
JOIN btqjxt.biz_org new_sender
  ON new_sender.org_code=old_sender.OrgCode AND new_sender.is_deleted=0
JOIN btjds.t_org old_recipient
  ON old_recipient.OrgID=COALESCE(mb.send_to_org, mb.reply_to_org)
JOIN btqjxt.biz_org new_recipient
  ON new_recipient.org_code=old_recipient.OrgCode AND new_recipient.is_deleted=0
JOIN btjds.sys_user old_user ON old_user.id=mb.message_sender
JOIN btqjxt.sys_user new_user
  ON new_user.username=old_user.usercode AND new_user.is_deleted=0;
