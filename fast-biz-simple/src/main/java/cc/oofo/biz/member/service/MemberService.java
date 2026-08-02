package cc.oofo.biz.member.service;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import cc.oofo.biz.member.entity.MemberQuery;
import cc.oofo.biz.member.entity.MemberDeptVo;
import cc.oofo.biz.member.entity.MemberRoleVo;
import cc.oofo.biz.member.entity.MemberSaveDto;
import cc.oofo.biz.member.entity.MemberVo;
import cc.oofo.framework.exception.BizException;
import cc.oofo.utils.IdUtil;
import cc.oofo.utils.PasswordUtil;
import cc.oofo.utils.context.AuditContextHolder;
import lombok.RequiredArgsConstructor;

/**
 * 单位内部用户管理。
 *
 * <p>与平台级 {@code /system/user} 分离：所有读写都固定到登录人的机构，且只能授予当前
 * 单位类型对应的管理员/业务子角色，避免单位管理员越权创建平台管理员。
 */
@Service
@RequiredArgsConstructor
public class MemberService {

    private static final String EXCLUDE_PLATFORM_USERS = """
             AND NOT EXISTS (
                 SELECT 1
                 FROM sys_users_roles platform_ur
                 JOIN sys_role platform_role ON platform_role.id=platform_ur.role_id
                 WHERE platform_ur.user_id=u.id AND platform_role.is_deleted=0
                   AND platform_role.code IN ('System', 'OLD_role_1', 'OLD_role_27')
             )
            """;

    private static final List<String> UNIT_ROLE_CODES = List.of("OLD_role_21", "OLD_role_48", "OLD_role_49");

    private static final List<String> INSTIT_ROLE_CODES = List.of("OLD_role_22", "OLD_role_51");

    private static final List<String> REGULATOR_ROLE_CODES = List.of("OLD_role_23", "OLD_role_52", "OLD_role_53");

    private final JdbcTemplate jdbc;

    public List<MemberVo> page(MemberQuery query) {
        String orgId = currentOrgId();
        List<Object> args = new ArrayList<>();
        String where = buildWhere(query, orgId, args);
        String sql = """
                SELECT u.id, u.username, u.nickname, u.phone, u.email, u.status,
                       u.dept_id, d.name AS dept_name,
                       GROUP_CONCAT(DISTINCT r.id ORDER BY r.name) AS role_ids,
                       GROUP_CONCAT(DISTINCT r.name ORDER BY r.name) AS role_names,
                       u.created_at
                FROM sys_user u
                LEFT JOIN biz_dept d ON d.id = u.dept_id AND d.is_deleted = 0
                LEFT JOIN sys_users_roles ur ON ur.user_id = u.id
                LEFT JOIN sys_role r ON r.id = ur.role_id AND r.is_deleted = 0
                """ + where + """
                GROUP BY u.id, u.username, u.nickname, u.phone, u.email, u.status,
                         u.dept_id, d.name, u.created_at
                ORDER BY u.created_at DESC, u.id
                LIMIT ? OFFSET ?
                """;
        args.add(query.safePageSize());
        args.add(query.offset());
        return jdbc.query(sql, this::mapMember, args.toArray());
    }

    public long count(MemberQuery query) {
        List<Object> args = new ArrayList<>();
        String where = buildWhere(query, currentOrgId(), args);
        Long count = jdbc.queryForObject("SELECT COUNT(*) FROM sys_user u " + where, Long.class, args.toArray());
        return count == null ? 0 : count;
    }

    public List<MemberRoleVo> assignableRoles() {
        List<String> codes = assignableRoleCodes();
        if (codes.isEmpty()) {
            return List.of();
        }
        String placeholders = String.join(",", java.util.Collections.nCopies(codes.size(), "?"));
        return jdbc.query("SELECT id, name FROM sys_role WHERE is_deleted = 0 AND is_enabled = 1 "
                + "AND code IN (" + placeholders + ") ORDER BY name",
                (rs, rowNum) -> new MemberRoleVo(rs.getString("id"), rs.getString("name")), codes.toArray());
    }

    public List<MemberDeptVo> departments() {
        return jdbc.query("SELECT id, name FROM biz_dept WHERE org_id=? AND is_deleted=0 AND status=1 ORDER BY name",
                (rs, rowNum) -> new MemberDeptVo(rs.getString("id"), rs.getString("name")), currentOrgId());
    }

    @Transactional
    public void add(MemberSaveDto dto) {
        validate(dto, true);
        String orgId = currentOrgId();
        ensureUsernameAvailable(dto.getUsername(), null);
        ensureDeptBelongsToOrg(dto.getDeptId(), orgId);
        Set<String> roles = validateRoles(dto.getRoleIds());

        String id = IdUtil.generateId();
        String currentUserId = currentUserId();
        jdbc.update("""
                INSERT INTO sys_user
                    (id, dept_id, org_id, username, password, email, phone, nickname, status,
                     created_at, updated_at, created_id, updated_id, is_deleted, pwd_reset_required)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, NOW(), NOW(), ?, ?, 0, 0)
                """,
                id, emptyToNull(dto.getDeptId()), orgId, dto.getUsername().trim(),
                PasswordUtil.create(dto.getPassword()), emptyToNull(dto.getEmail()), emptyToNull(dto.getPhone()),
                emptyToNull(dto.getNickname()), dto.getStatus() == null ? 0 : dto.getStatus(),
                currentUserId, currentUserId);
        saveRoles(id, roles);
    }

    @Transactional
    public void update(MemberSaveDto dto) {
        validate(dto, false);
        String orgId = currentOrgId();
        ensureOwned(dto.getId(), orgId);
        ensureUsernameAvailable(dto.getUsername(), dto.getId());
        ensureDeptBelongsToOrg(dto.getDeptId(), orgId);
        Set<String> roles = validateRoles(dto.getRoleIds());

        List<Object> args = new ArrayList<>();
        StringBuilder sql = new StringBuilder("UPDATE sys_user SET username=?, nickname=?, phone=?, email=?, "
                + "dept_id=?, status=?, updated_at=NOW(), updated_id=?");
        args.add(dto.getUsername().trim());
        args.add(emptyToNull(dto.getNickname()));
        args.add(emptyToNull(dto.getPhone()));
        args.add(emptyToNull(dto.getEmail()));
        args.add(emptyToNull(dto.getDeptId()));
        args.add(dto.getStatus() == null ? 0 : dto.getStatus());
        args.add(currentUserId());
        if (StringUtils.hasText(dto.getPassword())) {
            if (dto.getPassword().length() < 6) {
                throw new BizException("密码长度不能少于 6 位");
            }
            sql.append(", password=?, pwd_reset_required=0");
            args.add(PasswordUtil.create(dto.getPassword()));
        }
        sql.append(" WHERE id=? AND org_id=? AND is_deleted=0");
        args.add(dto.getId());
        args.add(orgId);
        if (jdbc.update(sql.toString(), args.toArray()) != 1) {
            throw new BizException("用户不存在或无权操作");
        }
        saveRoles(dto.getId(), roles);
    }

    @Transactional
    public void delete(String id) {
        String currentUserId = currentUserId();
        if (currentUserId.equals(id)) {
            throw new BizException("不能删除当前登录账号");
        }
        String orgId = currentOrgId();
        ensureOwned(id, orgId);
        jdbc.update("UPDATE sys_user SET is_deleted=1, updated_at=NOW(), updated_id=? "
                + "WHERE id=? AND org_id=? AND is_deleted=0", currentUserId, id, orgId);
        jdbc.update("DELETE FROM sys_users_roles WHERE user_id=?", id);
    }

    private String buildWhere(MemberQuery query, String orgId, List<Object> args) {
        StringBuilder where = new StringBuilder(" WHERE u.is_deleted=0 AND u.org_id=?");
        args.add(orgId);
        if (StringUtils.hasText(query.getUsername())) {
            where.append(" AND u.username LIKE ?");
            args.add("%" + query.getUsername().trim() + "%");
        }
        if (StringUtils.hasText(query.getNickname())) {
            where.append(" AND u.nickname LIKE ?");
            args.add("%" + query.getNickname().trim() + "%");
        }
        if (query.getStatus() != null) {
            where.append(" AND u.status=?");
            args.add(query.getStatus());
        }
        return where.append(EXCLUDE_PLATFORM_USERS).toString();
    }

    private MemberVo mapMember(ResultSet rs, int rowNum) throws SQLException {
        MemberVo item = new MemberVo();
        item.setId(rs.getString("id"));
        item.setUsername(rs.getString("username"));
        item.setNickname(rs.getString("nickname"));
        item.setPhone(rs.getString("phone"));
        item.setEmail(rs.getString("email"));
        item.setStatus(rs.getInt("status"));
        item.setDeptId(rs.getString("dept_id"));
        item.setDeptName(rs.getString("dept_name"));
        item.setRoleIds(splitCsv(rs.getString("role_ids")));
        item.setRoleNames(splitCsv(rs.getString("role_names")));
        item.setCreatedAt(rs.getTimestamp("created_at"));
        item.setCurrentUser(currentUserId().equals(item.getId()));
        return item;
    }

    private List<String> splitCsv(String value) {
        return StringUtils.hasText(value) ? List.of(value.split(",")) : List.of();
    }

    private void validate(MemberSaveDto dto, boolean create) {
        if (dto == null || !StringUtils.hasText(dto.getUsername())) {
            throw new BizException("用户名不能为空");
        }
        if (create && (!StringUtils.hasText(dto.getPassword()) || dto.getPassword().length() < 6)) {
            throw new BizException("初始密码不能少于 6 位");
        }
        if (!create && !StringUtils.hasText(dto.getId())) {
            throw new BizException("用户ID不能为空");
        }
        if (dto.getStatus() != null && (dto.getStatus() < 0 || dto.getStatus() > 2)) {
            throw new BizException("用户状态不正确");
        }
    }

    private void ensureUsernameAvailable(String username, String excludeId) {
        List<Object> args = new ArrayList<>();
        args.add(username.trim());
        String sql = "SELECT COUNT(*) FROM sys_user WHERE username=? AND is_deleted=0";
        if (excludeId != null) {
            sql += " AND id<>?";
            args.add(excludeId);
        }
        Long count = jdbc.queryForObject(sql, Long.class, args.toArray());
        if (count != null && count > 0) {
            throw new BizException("用户名已存在");
        }
    }

    private void ensureDeptBelongsToOrg(String deptId, String orgId) {
        if (!StringUtils.hasText(deptId)) {
            return;
        }
        Long count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM biz_dept WHERE id=? AND org_id=? AND is_deleted=0",
                Long.class, deptId, orgId);
        if (count == null || count == 0) {
            throw new BizException("所选部门不属于当前单位");
        }
    }

    private Set<String> validateRoles(List<String> roleIds) {
        if (roleIds == null || roleIds.isEmpty()) {
            throw new BizException("请至少选择一个角色");
        }
        Set<String> allowedIds = assignableRoles().stream().map(MemberRoleVo::getId)
                .collect(java.util.stream.Collectors.toSet());
        Set<String> requested = new LinkedHashSet<>(roleIds);
        if (!allowedIds.containsAll(requested)) {
            throw new BizException("包含当前账号无权授予的角色");
        }
        return requested;
    }

    private List<String> assignableRoleCodes() {
        Set<String> currentCodes = new java.util.HashSet<>(jdbc.queryForList(
                "SELECT r.code FROM sys_users_roles ur JOIN sys_role r ON r.id=ur.role_id "
                        + "WHERE ur.user_id=? AND r.is_deleted=0 AND r.is_enabled=1",
                String.class, currentUserId()));
        LinkedHashSet<String> allowed = new LinkedHashSet<>();
        if (currentCodes.contains("OLD_role_21")) {
            allowed.addAll(UNIT_ROLE_CODES);
        }
        if (currentCodes.contains("OLD_role_22")) {
            allowed.addAll(INSTIT_ROLE_CODES);
        }
        if (currentCodes.contains("OLD_role_23")) {
            allowed.addAll(REGULATOR_ROLE_CODES);
        }
        return new ArrayList<>(allowed);
    }

    private void ensureOwned(String id, String orgId) {
        Long count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM sys_user u WHERE u.id=? AND u.org_id=? AND u.is_deleted=0"
                        + EXCLUDE_PLATFORM_USERS,
                Long.class, id, orgId);
        if (count == null || count == 0) {
            throw new BizException("用户不存在或无权操作");
        }
    }

    private String currentOrgId() {
        try {
            String orgId = jdbc.queryForObject("SELECT org_id FROM sys_user WHERE id=? AND is_deleted=0",
                    String.class, currentUserId());
            if (!StringUtils.hasText(orgId)) {
                throw new BizException("当前账号未关联单位");
            }
            return orgId;
        } catch (EmptyResultDataAccessException e) {
            throw new BizException("当前账号不存在");
        }
    }

    private void saveRoles(String userId, Set<String> roles) {
        jdbc.update("DELETE FROM sys_users_roles WHERE user_id=?", userId);
        for (String roleId : roles) {
            jdbc.update("INSERT INTO sys_users_roles(user_id, role_id) VALUES (?, ?)", userId, roleId);
        }
    }

    private Object emptyToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String currentUserId() {
        String userId = AuditContextHolder.getUserIdOrDefault(null);
        if (!StringUtils.hasText(userId) || "NOT_LOGIN".equals(userId)) {
            throw new BizException("当前登录状态无效");
        }
        return userId;
    }
}
