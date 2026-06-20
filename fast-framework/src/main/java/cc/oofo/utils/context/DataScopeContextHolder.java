package cc.oofo.utils.context;

/**
 * 数据权限上下文 ThreadLocal 持有者(范式同 AuditContextHolder)。
 *
 * @author jlqj 重构
 */
public final class DataScopeContextHolder {

    private static final ThreadLocal<DataScopeContext> HOLDER = new ThreadLocal<>();

    private DataScopeContextHolder() {
    }

    public static void set(DataScopeContext ctx) {
        HOLDER.set(ctx);
    }

    public static DataScopeContext get() {
        return HOLDER.get();
    }

    public static void clear() {
        HOLDER.remove();
    }
}
