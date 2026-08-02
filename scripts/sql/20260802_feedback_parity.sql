-- 使用单位“我的反馈”与检定支持机构“客户反馈”。可重复执行。

CREATE TABLE IF NOT EXISTS biz_feedback_message (
    id varchar(27) NOT NULL COMMENT 'KSUID',
    sender_org_id varchar(32) NOT NULL COMMENT '发送机构',
    sender_user_id varchar(27) NOT NULL COMMENT '发送用户',
    recipient_org_id varchar(32) NOT NULL COMMENT '接收机构',
    reply_to_id varchar(27) DEFAULT NULL COMMENT '回复的原始反馈',
    contact_name varchar(50) DEFAULT NULL COMMENT '反馈联系人',
    contact_phone varchar(20) DEFAULT NULL COMMENT '联系电话',
    content text NOT NULL COMMENT '纯文本反馈内容',
    read_at timestamp(6) NULL DEFAULT NULL COMMENT '接收方阅读时间',
    created_at timestamp(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    is_deleted tinyint(1) NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_feedback_sender (sender_org_id, created_at),
    KEY idx_feedback_recipient (recipient_org_id, read_at, created_at),
    KEY idx_feedback_reply (reply_to_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='单位意见反馈会话';

INSERT INTO sys_menu
    (id, pid, name, code, type, status, path, component, icon,
     meta_title, meta_order, created_at, updated_at, is_deleted)
VALUES
    ('bizFeedbackMine000000000000', NULL, '我的反馈', 'biz:feedback:mine', 1, 1,
     '/biz/feedback/mine', '/biz/feedback/mine', 'lucide:message-square-text',
     '我的反馈', 80, NOW(), NOW(), 0),
    ('bizFeedbackSend000000000000', 'bizFeedbackMine000000000000', '提交反馈',
     'biz:feedback:send', 3, 1, NULL, NULL, NULL, '提交反馈', 1, NOW(), NOW(), 0),
    ('bizFeedbackCustomer00000000', NULL, '客户反馈', 'biz:feedback:customers', 1, 1,
     '/biz/feedback/customers', '/biz/feedback/customers', 'lucide:messages-square',
     '客户反馈', 80, NOW(), NOW(), 0),
    ('bizFeedbackReply00000000000', 'bizFeedbackCustomer00000000', '回复反馈',
     'biz:feedback:reply', 3, 1, NULL, NULL, NULL, '回复反馈', 1, NOW(), NOW(), 0)
ON DUPLICATE KEY UPDATE
    name=VALUES(name), code=VALUES(code), status=VALUES(status), path=VALUES(path),
    component=VALUES(component), icon=VALUES(icon), meta_title=VALUES(meta_title),
    meta_order=VALUES(meta_order), updated_at=NOW(), is_deleted=0;

INSERT INTO sys_roles_menus(role_id, menu_id)
SELECT r.id, m.id
FROM sys_role r
JOIN sys_menu m ON m.id='bizFeedbackMine000000000000'
                    OR m.pid='bizFeedbackMine000000000000'
WHERE r.code='OLD_role_21' AND r.is_deleted=0 AND m.is_deleted=0
  AND NOT EXISTS (
      SELECT 1 FROM sys_roles_menus rm WHERE rm.role_id=r.id AND rm.menu_id=m.id
  );

INSERT INTO sys_roles_menus(role_id, menu_id)
SELECT r.id, m.id
FROM sys_role r
JOIN sys_menu m ON m.id='bizFeedbackCustomer00000000'
                    OR m.pid='bizFeedbackCustomer00000000'
WHERE r.code='OLD_role_22' AND r.is_deleted=0 AND m.is_deleted=0
  AND NOT EXISTS (
      SELECT 1 FROM sys_roles_menus rm WHERE rm.role_id=r.id AND rm.menu_id=m.id
  );
