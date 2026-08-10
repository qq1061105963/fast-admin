package cc.oofo.system.file.controller;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import cc.oofo.framework.exception.BizException;
import cc.oofo.system.file.entity.dto.SysFileConfigSaveDto;
import cc.oofo.system.file.entity.query.SysFileConfigQuery;
import cc.oofo.system.file.service.SysFileConfigService;
import cn.dev33.satoken.stp.StpUtil;

class SysFileConfigControllerPermissionTest {

    @Test
    void everyStorageConfigurationEndpointChecksItsOwnPermission() {
        SysFileConfigService service = mock(SysFileConfigService.class);
        SysFileConfigController controller = new SysFileConfigController(service);
        SysFileConfigQuery query = new SysFileConfigQuery();
        when(service.page(query)).thenReturn(new Page<>());

        try (var stp = mockStatic(StpUtil.class)) {
            controller.page(query);
            controller.detail("config-1");
            controller.add(new SysFileConfigSaveDto());
            controller.update(new SysFileConfigSaveDto());
            controller.activate("config-1");
            controller.del("config-1");

            stp.verify(() -> StpUtil.checkPermission("system:file:config:list"), times(2));
            stp.verify(() -> StpUtil.checkPermission("system:file:config:add"));
            stp.verify(() -> StpUtil.checkPermission("system:file:config:edit"));
            stp.verify(() -> StpUtil.checkPermission("system:file:config:activate"));
            stp.verify(() -> StpUtil.checkPermission("system:file:config:delete"));
        }
    }

    @Test
    void deniedActivationNeverChangesTheActiveStorage() {
        SysFileConfigService service = mock(SysFileConfigService.class);
        SysFileConfigController controller = new SysFileConfigController(service);

        try (var stp = mockStatic(StpUtil.class)) {
            stp.when(() -> StpUtil.checkPermission("system:file:config:activate"))
                    .thenThrow(new BizException("无权限"));

            assertThatThrownBy(() -> controller.activate("config-1"))
                    .isInstanceOf(BizException.class)
                    .hasMessage("无权限");
            verifyNoInteractions(service);
        }
    }
}
