package cc.oofo.framework.exception.handler;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import cc.oofo.framework.web.response.HttpCode;
import cn.dev33.satoken.exception.NotPermissionException;

class GlobalExceptionHandlerTest {

    @Test
    void permissionDenialReturnsHttpAndBusinessCode403() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();

        var response = handler.notPermissionException(
                new NotPermissionException("estimation:quote:list", "login"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getCode()).isEqualTo(HttpCode.FORBIDDEN);
        assertThat(response.getBody().getMessage()).isEqualTo("您没有访问该资源的权限");
    }
}
