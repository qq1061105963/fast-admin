package cc.oofo.application.migration;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

class ProcessConfirmationMigrationTest {

    @Test
    void processConfirmationGateAndSeparatedPermissionArePackaged() throws IOException {
        String resource = "/db/migration/V119__estimation_process_confirmation.sql";
        String sql;
        try (var input = getClass().getResourceAsStream(resource)) {
            assertNotNull(input, resource + " must be packaged");
            sql = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }

        assertTrue(sql.contains("ADD COLUMN `process_confirmed_scheme_id` varchar(32)"));
        assertTrue(sql.contains("ADD COLUMN `process_confirmed_by` varchar(32)"));
        assertTrue(sql.contains("ADD COLUMN `process_confirmed_at` datetime(6)"));
        assertTrue(sql.contains("ADD COLUMN `process_confirmation_snapshot_json` longtext"));
        assertTrue(sql.contains("'estimation:quote:process:confirm'"));
        assertTrue(sql.contains("'ESTIMATION_PROCESS_ENGINEER','System'"));
        assertFalse(sql.contains("ESTIMATION_QUOTE_OPERATOR"));
        assertFalse(sql.contains("ESTIMATION_QUOTE_REVIEWER"));
    }
}
