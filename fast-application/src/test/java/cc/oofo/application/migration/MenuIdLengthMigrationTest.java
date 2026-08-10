package cc.oofo.application.migration;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

class MenuIdLengthMigrationTest {

    private static final Pattern MENU_ROW = Pattern.compile("(?m)^\\s*\\('([^']+)'(?:,|\\))");

    @Test
    void estimationEvaluationMenuIdsFitBaseSchema() throws IOException {
        assertMenuIdsFitBaseSchema("/db/migration/V114__estimation_time_feedback_evaluation.sql");
    }

    private void assertMenuIdsFitBaseSchema(String resource) throws IOException {
        try (var stream = getClass().getResourceAsStream(resource)) {
            assertNotNull(stream, resource + " must be packaged");
            String sql = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            var matcher = MENU_ROW.matcher(sql);
            int menuCount = 0;
            while (matcher.find()) {
                String id = matcher.group(1);
                assertTrue(id.length() <= 27,
                        () -> "menu id exceeds sys_menu.id varchar(27): " + id);
                menuCount++;
            }
            assertTrue(menuCount > 0, resource + " must contain menu rows");
        }
    }
}
