package cc.oofo.auth.security;

import java.util.Collections;
import java.util.List;

import org.springframework.stereotype.Component;

import cc.oofo.system.user.api.SysUserApi;
import cn.dev33.satoken.stp.StpInterface;
import lombok.RequiredArgsConstructor;

/**
 * 将系统角色和菜单权限接入 Sa-Token 接口鉴权。
 */
@Component
@RequiredArgsConstructor
public class SaTokenPermissionService implements StpInterface {

    private final SysUserApi sysUserApi;

    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        if (loginId == null) {
            return Collections.emptyList();
        }
        return sysUserApi.getUserPermissionCodes(loginId.toString());
    }

    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        if (loginId == null) {
            return Collections.emptyList();
        }
        return sysUserApi.getUserRoleCodes(loginId.toString());
    }
}
