package cc.oofo.biz.feedback.service;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Set;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import cc.oofo.biz.feedback.entity.FeedbackMessageVo;
import cc.oofo.biz.feedback.entity.FeedbackReplyDto;
import cc.oofo.biz.feedback.entity.FeedbackSendDto;
import cc.oofo.biz.feedback.entity.FeedbackSenderVo;
import cc.oofo.framework.exception.BizException;
import cc.oofo.utils.IdUtil;
import cc.oofo.utils.context.AuditContextHolder;
import lombok.RequiredArgsConstructor;

/** 三类单位角色意见反馈服务。 */
@Service
@RequiredArgsConstructor
public class FeedbackService {

    /** 老系统实际固定接收反馈的包头市检验检测中心信用代码。 */
    private static final String SUPPORT_ORG_CODE = "12150200460140776B";
    private static final int MAX_CONTENT_LENGTH = 5000;

    private final JdbcTemplate jdbc;

    public List<FeedbackMessageVo> myThread() {
        requireRole("OLD_role_21");
        String ownOrgId = currentOrgId();
        return thread(ownOrgId, supportOrgId(), ownOrgId);
    }

    public List<FeedbackSenderVo> senders() {
        requireRole("OLD_role_22");
        String ownOrgId = currentOrgId();
        return jdbc.query("""
                SELECT latest.sender_org_id AS org_id, o.name AS org_name,
                       latest.content AS latest_content, latest.created_at AS latest_at,
                       (SELECT COUNT(*) FROM biz_feedback_message unread
                        WHERE unread.sender_org_id=latest.sender_org_id
                          AND unread.recipient_org_id=? AND unread.read_at IS NULL
                          AND unread.is_deleted=0) AS unread_count
                FROM biz_feedback_message latest
                JOIN biz_org o ON o.id=latest.sender_org_id AND o.is_deleted=0
                WHERE latest.recipient_org_id=? AND latest.is_deleted=0
                  AND latest.id=(
                      SELECT newest.id FROM biz_feedback_message newest
                      WHERE newest.sender_org_id=latest.sender_org_id
                        AND newest.recipient_org_id=? AND newest.is_deleted=0
                      ORDER BY newest.created_at DESC, newest.id DESC LIMIT 1
                  )
                ORDER BY unread_count DESC, latest.created_at DESC
                """, (rs, rowNum) -> mapSender(rs), ownOrgId, ownOrgId, ownOrgId);
    }

    public List<FeedbackMessageVo> customerThread(String customerOrgId) {
        requireRole("OLD_role_22");
        ensureCustomer(customerOrgId);
        String ownOrgId = currentOrgId();
        return thread(customerOrgId, ownOrgId, ownOrgId);
    }

    @Transactional
    public void send(FeedbackSendDto dto) {
        requireRole("OLD_role_21");
        String content = validateContent(dto == null ? null : dto.getContent());
        String ownOrgId = currentOrgId();
        jdbc.update("""
                INSERT INTO biz_feedback_message
                    (id, sender_org_id, sender_user_id, recipient_org_id, contact_name,
                     contact_phone, content, created_at, is_deleted)
                VALUES (?, ?, ?, ?, ?, ?, ?, NOW(), 0)
                """, IdUtil.generateId(), ownOrgId, currentUserId(), supportOrgId(),
                clean(dto.getContactName()), clean(dto.getContactPhone()), content);
    }

    @Transactional
    public void reply(String customerOrgId, FeedbackReplyDto dto) {
        requireRole("OLD_role_22");
        ensureCustomer(customerOrgId);
        String content = validateContent(dto == null ? null : dto.getContent());
        String ownOrgId = currentOrgId();
        String replyToId = jdbc.queryForObject("""
                SELECT id FROM biz_feedback_message
                WHERE sender_org_id=? AND recipient_org_id=? AND is_deleted=0
                ORDER BY created_at DESC LIMIT 1
                """, String.class, customerOrgId, ownOrgId);
        jdbc.update("""
                INSERT INTO biz_feedback_message
                    (id, sender_org_id, sender_user_id, recipient_org_id, reply_to_id,
                     content, created_at, is_deleted)
                VALUES (?, ?, ?, ?, ?, ?, NOW(), 0)
                """, IdUtil.generateId(), ownOrgId, currentUserId(), customerOrgId, replyToId, content);
    }

    @Transactional
    public void markRead(String peerOrgId) {
        String ownOrgId = currentOrgId();
        ensureParticipant(peerOrgId, ownOrgId);
        jdbc.update("""
                UPDATE biz_feedback_message SET read_at=NOW()
                WHERE sender_org_id=? AND recipient_org_id=? AND read_at IS NULL AND is_deleted=0
                """, peerOrgId, ownOrgId);
    }

    private List<FeedbackMessageVo> thread(String customerOrgId, String supportOrgId, String viewerOrgId) {
        return jdbc.query("""
                SELECT m.id, m.sender_org_id, o.name AS sender_org_name, m.contact_name,
                       m.contact_phone, m.content, m.created_at, m.read_at
                FROM biz_feedback_message m
                JOIN biz_org o ON o.id=m.sender_org_id AND o.is_deleted=0
                WHERE m.is_deleted=0 AND (
                    (m.sender_org_id=? AND m.recipient_org_id=?) OR
                    (m.sender_org_id=? AND m.recipient_org_id=?))
                ORDER BY m.created_at ASC, m.id ASC
                """, (rs, rowNum) -> mapMessage(rs, viewerOrgId),
                customerOrgId, supportOrgId, supportOrgId, customerOrgId);
    }

    private FeedbackMessageVo mapMessage(ResultSet rs, String viewerOrgId) throws SQLException {
        FeedbackMessageVo vo = new FeedbackMessageVo();
        vo.setId(rs.getString("id"));
        vo.setSenderOrgId(rs.getString("sender_org_id"));
        vo.setSenderOrgName(rs.getString("sender_org_name"));
        vo.setContactName(rs.getString("contact_name"));
        vo.setContactPhone(rs.getString("contact_phone"));
        vo.setContent(rs.getString("content"));
        vo.setCreatedAt(rs.getTimestamp("created_at"));
        vo.setReadAt(rs.getTimestamp("read_at"));
        vo.setOwn(viewerOrgId.equals(vo.getSenderOrgId()));
        return vo;
    }

    private FeedbackSenderVo mapSender(ResultSet rs) throws SQLException {
        FeedbackSenderVo vo = new FeedbackSenderVo();
        vo.setOrgId(rs.getString("org_id"));
        vo.setOrgName(rs.getString("org_name"));
        vo.setLatestContent(rs.getString("latest_content"));
        vo.setLatestAt(rs.getTimestamp("latest_at"));
        vo.setUnreadCount(rs.getLong("unread_count"));
        return vo;
    }

    private void ensureCustomer(String customerOrgId) {
        if (!StringUtils.hasText(customerOrgId)) {
            throw new BizException("反馈单位不能为空");
        }
        Long count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM biz_feedback_message
                WHERE sender_org_id=? AND recipient_org_id=? AND is_deleted=0
                """, Long.class, customerOrgId, currentOrgId());
        if (count == null || count == 0) {
            throw new BizException("反馈会话不存在或无权查看");
        }
    }

    private void ensureParticipant(String peerOrgId, String ownOrgId) {
        Long count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM biz_feedback_message WHERE is_deleted=0 AND (
                    (sender_org_id=? AND recipient_org_id=?) OR
                    (sender_org_id=? AND recipient_org_id=?))
                """, Long.class, peerOrgId, ownOrgId, ownOrgId, peerOrgId);
        if (count == null || count == 0) {
            throw new BizException("反馈会话不存在或无权操作");
        }
    }

    private String supportOrgId() {
        List<String> ids = jdbc.queryForList(
                "SELECT id FROM biz_org WHERE org_code=? AND is_deleted=0", String.class, SUPPORT_ORG_CODE);
        if (ids.isEmpty()) {
            throw new BizException("系统未配置反馈受理机构");
        }
        return ids.get(0);
    }

    private void requireRole(String requiredCode) {
        Set<String> codes = Set.copyOf(jdbc.queryForList("""
                SELECT r.code FROM sys_users_roles ur
                JOIN sys_role r ON r.id=ur.role_id
                WHERE ur.user_id=? AND r.is_deleted=0 AND r.is_enabled=1
                """, String.class, currentUserId()));
        if (!codes.contains(requiredCode)) {
            throw new BizException("当前账号无权使用该反馈功能");
        }
    }

    private String currentOrgId() {
        List<String> orgIds = jdbc.queryForList(
                "SELECT org_id FROM sys_user WHERE id=? AND is_deleted=0", String.class, currentUserId());
        String orgId = orgIds.isEmpty() ? null : orgIds.get(0);
        if (!StringUtils.hasText(orgId)) {
            throw new BizException("当前账号未关联单位");
        }
        return orgId;
    }

    private String currentUserId() {
        String userId = AuditContextHolder.getUserIdOrDefault(null);
        if (!StringUtils.hasText(userId) || "NOT_LOGIN".equals(userId)) {
            throw new BizException("当前登录状态无效");
        }
        return userId;
    }

    private String validateContent(String content) {
        if (!StringUtils.hasText(content)) {
            throw new BizException("反馈内容不能为空");
        }
        String result = content.trim();
        if (result.length() > MAX_CONTENT_LENGTH) {
            throw new BizException("反馈内容不能超过 5000 字");
        }
        return result;
    }

    private String clean(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
