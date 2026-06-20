package cc.oofo.auth.security.datascope;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import cc.oofo.utils.context.DataScopeContext;
import lombok.RequiredArgsConstructor;

/**
 * 解析登录用户的数据权限范围(机构集合)。
 *
 * <p>用 JdbcTemplate 直查(绕开 MyBatis-Plus 数据权限拦截器,避免解析自身递归过滤)。
 * 范围取用户多角色中**最宽**者(data_scope 数值最小=最宽:1全部)。
 *
 * @author jlqj 重构
 */
@Component
@RequiredArgsConstructor
public class DataScopeResolver {

    private final JdbcTemplate jdbc;

    public DataScopeContext resolve(String userId) {
        // 1) 最宽数据范围(无角色 → 视为全部,fail-open)
        Integer scope = firstInt(jdbc.queryForList(
                "SELECT MIN(r.data_scope) FROM sys_users_roles ur JOIN sys_role r ON r.id = ur.role_id "
                        + "WHERE ur.user_id = ? AND r.is_deleted = 0",
                Integer.class, userId));
        if (scope == null || scope == DataScopeContext.ALL) {
            return new DataScopeContext(DataScopeContext.ALL, null);
        }
        // 2) 用户所属机构
        String orgId = firstStr(jdbc.queryForList(
                "SELECT org_id FROM sys_user WHERE id = ?", String.class, userId));

        // 4) 本辖区:取用户机构 area_code,去尾零作前缀(150200→1502 覆盖全市;150204→本区)
        if (scope == DataScopeContext.AREA) {
            String prefix = null;
            if (orgId != null && !orgId.isEmpty()) {
                String area = firstStr(jdbc.queryForList(
                        "SELECT area_code FROM biz_org WHERE id = ?", String.class, orgId));
                if (area != null && !area.isBlank()) {
                    prefix = area.replaceAll("0+$", "");
                }
            }
            return new DataScopeContext(DataScopeContext.AREA, null, prefix);
        }

        Set<String> ids = new HashSet<>();
        if (orgId != null && !orgId.isEmpty()) {
            ids.add(orgId);
            // 3) 本机构及下级:biz_org.ancestors 含本机构id 的即下级
            if (scope == DataScopeContext.ORG_AND_CHILD) {
                ids.addAll(jdbc.queryForList(
                        "SELECT id FROM biz_org WHERE FIND_IN_SET(?, ancestors)", String.class, orgId));
            }
        }
        return new DataScopeContext(scope, ids);
    }

    private Integer firstInt(List<Integer> l) {
        return (l == null || l.isEmpty()) ? null : l.get(0);
    }

    private String firstStr(List<String> l) {
        return (l == null || l.isEmpty()) ? null : l.get(0);
    }
}
