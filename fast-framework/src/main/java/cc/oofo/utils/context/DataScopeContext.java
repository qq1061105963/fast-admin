package cc.oofo.utils.context;

import java.util.Set;

/**
 * 当前请求的数据权限上下文(由 fast-system 的 DataScopeFilter 按登录用户解析后写入,
 * 持久层 DataScopeHandler 读取以注入机构过滤)。
 *
 * <p>scopeType:1=全部(不过滤) 2=本机构及下级 3=本机构 4=本辖区(按行政区划 area_code)。
 * orgIds:机构树范围(scope 2/3)允许的机构ID集合;为空集表示看不到任何机构数据。
 * areaPrefix:辖区范围(scope 4)的 area_code 前缀(去尾零,如 150200→1502),用子查询过滤。
 *
 * @author jlqj 重构
 */
public class DataScopeContext {

    public static final int ALL = 1;
    public static final int ORG_AND_CHILD = 2;
    public static final int ORG = 3;
    public static final int AREA = 4;

    private final int scopeType;
    private final Set<String> orgIds;
    private final String areaPrefix;

    /** 机构树范围(2/3) */
    public DataScopeContext(int scopeType, Set<String> orgIds) {
        this(scopeType, orgIds, null);
    }

    /** 通用(辖区 4 传 areaPrefix) */
    public DataScopeContext(int scopeType, Set<String> orgIds, String areaPrefix) {
        this.scopeType = scopeType;
        this.orgIds = orgIds;
        this.areaPrefix = areaPrefix;
    }

    public int getScopeType() {
        return scopeType;
    }

    public Set<String> getOrgIds() {
        return orgIds;
    }

    public String getAreaPrefix() {
        return areaPrefix;
    }

    /** 是否需要过滤(全部=否) */
    public boolean isRestricted() {
        return scopeType != ALL;
    }
}
