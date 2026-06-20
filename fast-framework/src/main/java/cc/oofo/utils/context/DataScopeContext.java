package cc.oofo.utils.context;

import java.util.Set;

/**
 * 当前请求的数据权限上下文(由 fast-system 的 DataScopeFilter 按登录用户解析后写入,
 * 持久层 DataScopeHandler 读取以注入机构过滤)。
 *
 * <p>scopeType:1=全部(不过滤) 2=本机构及下级 3=本机构(4 仅本人/5 自定义为后续)。
 * orgIds:受限范围(scopeType≠1 时)允许的机构ID集合;为空集表示"看不到任何机构数据"。
 *
 * @author jlqj 重构
 */
public class DataScopeContext {

    public static final int ALL = 1;
    public static final int ORG_AND_CHILD = 2;
    public static final int ORG = 3;

    private final int scopeType;
    private final Set<String> orgIds;

    public DataScopeContext(int scopeType, Set<String> orgIds) {
        this.scopeType = scopeType;
        this.orgIds = orgIds;
    }

    public int getScopeType() {
        return scopeType;
    }

    public Set<String> getOrgIds() {
        return orgIds;
    }

    /** 是否需要过滤(全部=否) */
    public boolean isRestricted() {
        return scopeType != ALL;
    }
}
