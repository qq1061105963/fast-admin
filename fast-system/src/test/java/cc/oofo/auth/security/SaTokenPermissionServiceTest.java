package cc.oofo.auth.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;

import cc.oofo.system.user.api.SysUserApi;

class SaTokenPermissionServiceTest {

    @Test
    void delegatesPermissionAndRoleLookupsToSystemUsers() {
        SysUserApi userApi = mock(SysUserApi.class);
        when(userApi.getUserPermissionCodes("user-1"))
                .thenReturn(List.of("estimation:quote:list", "estimation:quote:add"));
        when(userApi.getUserRoleCodes("user-1"))
                .thenReturn(List.of("ESTIMATION_QUOTE_OPERATOR"));
        SaTokenPermissionService service = new SaTokenPermissionService(userApi);

        assertThat(service.getPermissionList("user-1", "login"))
                .containsExactly("estimation:quote:list", "estimation:quote:add");
        assertThat(service.getRoleList("user-1", "login"))
                .containsExactly("ESTIMATION_QUOTE_OPERATOR");
    }

    @Test
    void nullLoginIdNeverQueriesTheDatabase() {
        SysUserApi userApi = mock(SysUserApi.class);
        SaTokenPermissionService service = new SaTokenPermissionService(userApi);

        assertThat(service.getPermissionList(null, "login")).isEmpty();
        assertThat(service.getRoleList(null, "login")).isEmpty();

        verify(userApi, never()).getUserPermissionCodes(org.mockito.ArgumentMatchers.anyString());
        verify(userApi, never()).getUserRoleCodes(org.mockito.ArgumentMatchers.anyString());
    }
}
