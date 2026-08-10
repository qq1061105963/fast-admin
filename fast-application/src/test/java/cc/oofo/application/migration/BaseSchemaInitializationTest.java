package cc.oofo.application.migration;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

class BaseSchemaInitializationTest {

    private static final Pattern DATABASE_SWITCH = Pattern.compile(
            "(?im)^\\s*(?:CREATE\\s+DATABASE|USE\\s+`)");

    @Test
    void baseSchemaUsesTheDatabaseSelectedByTheCaller() throws IOException {
        Path script = findProjectFile("scripts/sql/fast_admin_init.sql");
        String sql = Files.readString(script, StandardCharsets.UTF_8);

        assertTrue(sql.contains("CREATE TABLE `sys_menu`"), "base schema must include fast-admin tables");
        assertFalse(DATABASE_SWITCH.matcher(sql).find(),
                "base schema must not create or switch to a hard-coded database");
    }

    private static Path findProjectFile(String relativePath) {
        Path directory = Path.of("").toAbsolutePath();
        while (directory != null) {
            Path candidate = directory.resolve(relativePath);
            if (Files.isRegularFile(candidate)) return candidate;
            directory = directory.getParent();
        }
        throw new IllegalStateException("Project file not found: " + relativePath);
    }
}
