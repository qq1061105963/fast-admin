package cc.oofo.application.migration;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

class QixianMenuRemovalMigrationTest {

    @Test
    void removesOnlyQixianBusinessMenuTreesAndTheirRoleLinks() throws IOException {
        String resource = "/db/migration/V120__remove_qixian_business_menus.sql";
        var input = getClass().getResourceAsStream(resource);
        assertNotNull(input, resource + " must be packaged");

        String sql;
        try (input) {
            sql = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }

        List<String> roots = List.of(
                "qixian_training", "qixian_student", "qixian_exam", "qixian_portal",
                "qixian_stat", "qixian_standard", "qixian_integration");
        for (String root : roots) {
            assertTrue(sql.contains("'" + root + "'"), "missing menu root: " + root);
        }

        assertTrue(sql.contains("UPDATE `sys_menu`"));
        assertTrue(sql.contains("`status` = 0"));
        assertTrue(sql.contains("`is_deleted` = 1"));
        assertTrue(sql.contains("DELETE role_menu"));
        assertTrue(sql.contains("`sys_roles_menus`"));
        assertFalse(sql.contains("qix_usr_"), "system user permissions must remain available");
        assertFalse(sql.contains("DELETE FROM `sys_role`"), "business roles are outside menu cleanup scope");
    }
}
