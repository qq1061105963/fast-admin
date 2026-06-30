package cc.oofo.database.permission;

import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.extension.plugins.handler.DataPermissionHandler;

import cc.oofo.utils.context.DataScopeContext;
import cc.oofo.utils.context.DataScopeContextHolder;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.operators.conditional.AndExpression;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;

/**
 * 数据权限 SQL 注入处理器(RuoYi 式机构数据范围)。
 *
 * <p>按当前请求的 {@link DataScopeContext} 给受控 biz 表的查询追加 {@code 机构列 IN (...)}。
 * fail-open 安全设计:无上下文 / 范围=全部 / 表未登记 → 原样返回(不过滤),
 * 故 admin(全部)与所有非 biz 查询(登录/菜单/字典)均不受影响。
 *
 * @author jlqj 重构
 */
public class DataScopeHandler implements DataPermissionHandler {

    /**
     * mapper 全限定名 → 该表机构列(多列逗号分隔,按 OR 组合)。仅登记主业务表;明细/证书/统计/公众查询不过滤。
     *
     * <p>委托登记两列 {@code client_org_id,veri_org_id}:使用单位天然只命中 client(自己的委托单),
     * 检定机构天然只命中 veri(发给自己的委托单)→ 一个 OR 过滤同时满足双方视角,无需角色上下文。
     */
    private static final Map<String, String> ORG_COLUMN = Map.of(
            "cc.oofo.biz.org.mapper.OrgMapper", "id",
            "cc.oofo.biz.dept.mapper.DeptMapper", "org_id",
            "cc.oofo.biz.meter.mapper.MeterMapper", "org_id",
            "cc.oofo.biz.apply.mapper.ApplyMapper", "apply_org_id",
            "cc.oofo.biz.delegate.mapper.DelegateMapper", "client_org_id,veri_org_id");

    @Override
    public Expression getSqlSegment(Expression where, String mappedStatementId) {
        DataScopeContext ctx = DataScopeContextHolder.get();
        if (ctx == null || !ctx.isRestricted()) {
            return where;
        }
        String columns = resolveColumn(mappedStatementId);
        if (columns == null) {
            return where;
        }
        String inClause;
        if (ctx.getScopeType() == DataScopeContext.AREA) {
            // 本辖区:按 biz_org.area_code 前缀子查询(biz_meter 等无 area_code,经 org_id 关联)
            String prefix = ctx.getAreaPrefix();
            inClause = (prefix == null || prefix.isEmpty())
                    ? "'__none__'"
                    : "SELECT id FROM biz_org WHERE area_code LIKE '" + prefix.replace("'", "") + "%'";
        } else {
            // 机构树(2/3):机构ID 字面列表;空集 → 哨兵看不到任何数据
            Set<String> orgIds = ctx.getOrgIds();
            inClause = (orgIds == null || orgIds.isEmpty())
                    ? "'__none__'"
                    : orgIds.stream().map(id -> "'" + id.replace("'", "") + "'").collect(Collectors.joining(","));
        }
        // 多列(如委托 client_org_id,veri_org_id)按 OR 组合:任一机构列命中即可见
        String cond = java.util.Arrays.stream(columns.split(","))
                .map(c -> c.trim() + " IN (" + inClause + ")")
                .collect(Collectors.joining(" OR "));
        if (columns.contains(",")) {
            cond = "(" + cond + ")";
        }
        try {
            Expression scope = CCJSqlParserUtil.parseCondExpression(cond);
            return where == null ? scope : new AndExpression(where, scope);
        } catch (Exception e) {
            // 解析异常时 fail-open(不过滤),避免拦截器破坏全部查询
            return where;
        }
    }

    /** mappedStatementId 形如 mapperFQN.method → 取登记的机构列 */
    private String resolveColumn(String mappedStatementId) {
        if (mappedStatementId == null) {
            return null;
        }
        for (Map.Entry<String, String> e : ORG_COLUMN.entrySet()) {
            if (mappedStatementId.startsWith(e.getKey() + ".")) {
                return e.getValue();
            }
        }
        return null;
    }
}
