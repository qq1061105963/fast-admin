package cc.oofo.auth.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

class PermissionQueryContractTest {

    @Test
    void permissionQueryIgnoresDisabledAndDeletedRoles() throws IOException {
        String xml;
        try (var stream = getClass().getResourceAsStream("/mapper/SysMenuMapper.xml")) {
            assertNotNull(stream, "SysMenuMapper.xml must be packaged");
            xml = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }

        assertThat(xml).contains("INNER JOIN sys_role r ON r.id = ur.role_id");
        assertThat(xml).contains("r.is_enabled = 1");
        assertThat(xml).contains("r.is_deleted = false");
    }
}
