package cc.oofo.application.migration;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

class MySql57CompatibilityTest {

    private static final Pattern MYSQL_8_COLLATION = Pattern.compile(
            "(?i)utf8mb4_0900_ai_ci");
    private static final Pattern DATABASE_SWITCH = Pattern.compile(
            "(?im)^\\s*(?:CREATE\\s+DATABASE|USE\\s+`)");

    @Test
    void sqlScriptsUseMySql57CompatibleCollationAndCallerSelectedDatabase() throws IOException {
        Path sqlDirectory = findProjectFile("scripts/sql");
        List<Path> scripts;
        try (var paths = Files.walk(sqlDirectory)) {
            scripts = paths.filter(path -> Files.isRegularFile(path)
                            && path.getFileName().toString().endsWith(".sql"))
                    .sorted()
                    .toList();
        }

        assertFalse(scripts.isEmpty(), "SQL scripts must exist");
        for (Path script : scripts) {
            assertMySql57Compatible(Files.readString(script, StandardCharsets.UTF_8), script.toString());
        }
    }

    @Test
    void everyFlywayMigrationIsPackagedAndMySql57Compatible() throws IOException {
        Path projectRoot = findProjectFile("scripts/sql").getParent().getParent();
        Map<Path, String> migrationDirectories = Map.of(
                projectRoot.resolve("scripts/sql/estimation"), "db/migration/",
                projectRoot.resolve("scripts/sql/legacy-migration"), "db/legacy-migration/");
        int migrationCount = 0;

        for (var migrationDirectory : migrationDirectories.entrySet()) {
            List<Path> migrations;
            try (var paths = Files.list(migrationDirectory.getKey())) {
                migrations = paths.filter(path -> Files.isRegularFile(path)
                                && path.getFileName().toString().matches("V.+__.+\\.sql"))
                        .sorted()
                        .toList();
            }
            for (Path migration : migrations) {
                String resource = migrationDirectory.getValue() + migration.getFileName();
                try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
                    assertNotNull(input, resource + " must be packaged");
                    assertMySql57Compatible(
                            new String(input.readAllBytes(), StandardCharsets.UTF_8), resource);
                }
                migrationCount++;
            }
        }

        assertTrue(migrationCount > 0, "Flyway migrations must exist");
    }

    @Test
    void injectedJdbcUrlStillScopesMetadataToTheSelectedDatabase() throws IOException {
        String databaseConfig = Files.readString(findProjectFile(
                "fast-application/src/main/resources/config/application-database.yml"), StandardCharsets.UTF_8);
        assertTrue(databaseConfig.contains("url: ${SPRING_DATASOURCE_URL}"));
        assertTrue(databaseConfig.contains("nullCatalogMeansCurrent: true"),
                "Hikari must scope metadata even when the JDBC URL is injected at runtime");

        String compose = Files.readString(findProjectFile("deploy/docker-compose.yml"), StandardCharsets.UTF_8);
        assertTrue(compose.contains(
                "SPRING_DATASOURCE_URL: ${SPRING_DATASOURCE_URL:?set SPRING_DATASOURCE_URL}"));
        assertFalse(compose.contains("jdbc:mysql://mysql:"),
                "default deployment must not silently connect to a local Compose database");
    }

    private static void assertMySql57Compatible(String sql, String source) {
        assertFalse(MYSQL_8_COLLATION.matcher(sql).find(),
                source + " must not use a MySQL 8-only collation");
        assertFalse(DATABASE_SWITCH.matcher(sql).find(),
                source + " must use the database selected by the caller");
    }

    private static Path findProjectFile(String relativePath) {
        Path directory = Path.of("").toAbsolutePath();
        while (directory != null) {
            Path candidate = directory.resolve(relativePath);
            if (Files.exists(candidate)) return candidate;
            directory = directory.getParent();
        }
        throw new IllegalStateException("Project file not found: " + relativePath);
    }
}
