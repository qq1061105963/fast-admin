package cc.oofo.application.migration;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

class DefaultFileStorageMigrationTest {

    @Test
    void defaultLocalStorageOnlyAppliesWhenNoActiveConfigurationExists() throws IOException {
        String sql = Files.readString(
                findProjectFile("scripts/sql/estimation/V115__default_local_file_storage.sql"),
                StandardCharsets.UTF_8);

        assertTrue(sql.contains("JSON_OBJECT('basePath', './data')"));
        assertTrue(sql.contains("WHERE NOT EXISTS"));
        assertTrue(sql.contains("`is_active` = 1 AND `is_deleted` = 0"));
        assertFalse(sql.contains("accessKey"));
        assertFalse(sql.contains("secretKey"));
        assertFalse(sql.contains("password"));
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
