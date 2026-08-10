package cc.oofo.application.migration;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.JarURLConnection;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.jar.JarEntry;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

class FlywayResourceIsolationTest {

    private static final Pattern MIGRATION_NAME = Pattern.compile("V(\\d+)__.+\\.sql");

    @Test
    void runtimeMigrationLocationsExactlyMatchTheirSourceDirectories() throws Exception {
        Path projectRoot = findProjectFile("scripts/sql").getParent().getParent();
        Map<String, byte[]> estimationSource = readDirectory(projectRoot.resolve("scripts/sql/estimation"));
        Map<String, byte[]> legacySource = readDirectory(projectRoot.resolve("scripts/sql/legacy-migration"));
        Map<String, byte[]> estimationRuntime = readRuntimeDirectory("db/migration");
        Map<String, byte[]> legacyRuntime = readRuntimeDirectory("db/legacy-migration");

        assertFalse(estimationSource.isEmpty(), "estimation migrations must exist");
        assertFalse(legacySource.isEmpty(), "legacy migrations must exist");
        assertEquals(estimationSource.keySet(), estimationRuntime.keySet(),
                "db/migration must contain only estimation migrations");
        assertEquals(legacySource.keySet(), legacyRuntime.keySet(),
                "db/legacy-migration must contain only legacy migrations");

        for (String name : estimationSource.keySet()) {
            assertArrayEquals(estimationSource.get(name), estimationRuntime.get(name),
                    "packaged estimation migration differs from source: " + name);
            assertTrue(version(name) >= 100, "default migration location contains a legacy version: " + name);
        }
        for (String name : legacySource.keySet()) {
            assertArrayEquals(legacySource.get(name), legacyRuntime.get(name),
                    "packaged legacy migration differs from source: " + name);
            assertTrue(version(name) < 100, "legacy migration location contains an estimation version: " + name);
        }
        assertTrue(estimationSource.keySet().stream().noneMatch(legacySource::containsKey),
                "default and legacy migration locations must not overlap");
    }

    private static Map<String, byte[]> readDirectory(Path directory) throws IOException {
        Map<String, byte[]> migrations = new TreeMap<>();
        try (var files = Files.list(directory)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                String name = file.getFileName().toString();
                if (MIGRATION_NAME.matcher(name).matches()) migrations.put(name, Files.readAllBytes(file));
            }
        }
        return migrations;
    }

    private static Map<String, byte[]> readRuntimeDirectory(String resourceDirectory)
            throws IOException, URISyntaxException {
        Map<String, byte[]> migrations = new LinkedHashMap<>();
        Enumeration<URL> resources = FlywayResourceIsolationTest.class.getClassLoader()
                .getResources(resourceDirectory);
        while (resources.hasMoreElements()) {
            URL resource = resources.nextElement();
            if ("file".equals(resource.getProtocol())) {
                migrations.putAll(readDirectory(Path.of(resource.toURI())));
            } else if ("jar".equals(resource.getProtocol())) {
                JarURLConnection connection = (JarURLConnection) resource.openConnection();
                try (var jar = connection.getJarFile()) {
                    Enumeration<JarEntry> entries = jar.entries();
                    while (entries.hasMoreElements()) {
                        JarEntry entry = entries.nextElement();
                        String prefix = resourceDirectory + "/";
                        if (entry.isDirectory() || !entry.getName().startsWith(prefix)) continue;
                        String name = entry.getName().substring(prefix.length());
                        if (name.contains("/") || !MIGRATION_NAME.matcher(name).matches()) continue;
                        try (var input = jar.getInputStream(entry)) {
                            migrations.put(name, input.readAllBytes());
                        }
                    }
                }
            }
        }
        return new TreeMap<>(migrations);
    }

    private static int version(String name) {
        Matcher matcher = MIGRATION_NAME.matcher(name);
        assertTrue(matcher.matches(), "invalid Flyway migration name: " + name);
        return Integer.parseInt(matcher.group(1));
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
