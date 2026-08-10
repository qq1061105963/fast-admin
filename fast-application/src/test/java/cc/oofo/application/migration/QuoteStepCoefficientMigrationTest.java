package cc.oofo.application.migration;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

class QuoteStepCoefficientMigrationTest {

    @Test
    void quoteStepCoefficientsAndRuleTraceArePackagedWithSafeDefaults() throws IOException {
        String resource = "/db/migration/V118__estimation_quote_step_coefficients.sql";
        String sql;
        try (var input = getClass().getResourceAsStream(resource)) {
            assertNotNull(input, resource + " must be packaged");
            sql = new String(input.readAllBytes(), StandardCharsets.UTF_8)
                    .replaceAll("\\s+", " ");
        }

        assertTrue(sql.contains("ADD COLUMN `material_coefficient` decimal(18,6) NOT NULL DEFAULT 1"));
        assertTrue(sql.contains("ADD COLUMN `difficulty_coefficient` decimal(18,6) NOT NULL DEFAULT 1"));
        assertTrue(sql.contains("ADD COLUMN `change_rule_code` varchar(64) DEFAULT NULL"));
    }
}
