package cc.oofo.auth.security.filter;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.lang.NonNull;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import cc.oofo.auth.security.datascope.DataScopeResolver;
import cc.oofo.utils.context.DataScopeContextHolder;
import cn.dev33.satoken.stp.StpUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

/**
 * 按登录用户解析数据权限范围并写入 ThreadLocal(范式同 AuditContextFilter)。
 * 持久层 DataScopeHandler 读取以注入机构过滤;请求结束清理。
 *
 * @author jlqj 重构
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
@RequiredArgsConstructor
public class DataScopeFilter implements HandlerInterceptor {

    private final DataScopeResolver resolver;

    @Override
    public boolean preHandle(@NonNull HttpServletRequest request, @NonNull HttpServletResponse response,
            @NonNull Object handler) {
        if (StpUtil.isLogin()) {
            try {
                DataScopeContextHolder.set(resolver.resolve(StpUtil.getLoginIdAsString()));
            } catch (Exception e) {
                // 解析失败 fail-open(不设上下文=不过滤),不阻断请求
                DataScopeContextHolder.clear();
            }
        }
        return true;
    }

    @Override
    public void afterCompletion(@NonNull HttpServletRequest request, @NonNull HttpServletResponse response,
            @NonNull Object handler, @Nullable Exception ex) {
        DataScopeContextHolder.clear();
    }
}
