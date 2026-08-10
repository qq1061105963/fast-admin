package cc.oofo.application.migration;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

class ActiveUniquenessMigrationTest {

    @Test
    void logicalDeleteUniqueKeysOnlyConstrainActiveRows() throws IOException {
        String resource = "/db/migration/V117__estimation_active_uniqueness_and_indexes.sql";
        String sql;
        try (var input = getClass().getResourceAsStream(resource)) {
            assertNotNull(input, resource + " must be packaged");
            sql = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
        String previousResource = "/db/migration/V105__estimation_cost_breakdown.sql";
        String previousSql;
        try (var input = getClass().getResourceAsStream(previousResource)) {
            assertNotNull(input, previousResource + " must be packaged");
            previousSql = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }

        List<String> generatedColumns = List.of(
                "active_task_no", "active_source_task_id", "active_task_id", "active_scheme_id",
                "active_code", "active_equipment_code", "active_material_code", "active_part_no",
                "active_drawing_revision", "active_history_part_id");
        for (String column : generatedColumns) {
            assertTrue(sql.contains("`" + column + "`"), "missing active-only key column: " + column);
        }

        List<String> rebuiltIndexes = List.of(
                "uk_est_task_no", "uk_est_task_active_source", "uk_est_candidate_rank", "uk_est_step_seq",
                "uk_est_preview_page", "uk_est_process_code", "uk_est_rate_version", "uk_est_material_version",
                "uk_est_rule_version", "uk_est_history_source_task", "uk_est_history_step",
                "uk_est_history_part_revision", "uk_est_feedback_step");
        for (String index : rebuiltIndexes) {
            assertTrue(sql.contains("UNIQUE KEY `" + index + "`"), "missing active-only unique key: " + index);
        }

        assertTrue(sql.contains("GENERATED ALWAYS AS (IF(`is_deleted` = 0"),
                "active-only keys must use a MySQL 5.7-compatible generated column");
        assertTrue(sql.contains("`review_status` <> 'VOIDED'"),
                "voided quote children must not block a replacement active version");
        assertTrue(previousSql.contains("DROP INDEX `uk_est_candidate_rank`")
                        && previousSql.contains("ADD KEY `idx_est_candidate_rank`")
                        && sql.contains("DROP INDEX `idx_est_candidate_rank`")
                        && sql.contains("ADD UNIQUE KEY `uk_est_candidate_rank`"),
                "candidate rank index must follow the V105 non-unique to V117 active-unique chain");
        assertTrue(previousSql.contains("DROP INDEX `uk_est_step_seq`")
                        && previousSql.contains("ADD KEY `idx_est_step_seq`")
                        && sql.contains("DROP INDEX `idx_est_step_seq`")
                        && sql.contains("ADD UNIQUE KEY `uk_est_step_seq`"),
                "quote step index must follow the V105 non-unique to V117 active-unique chain");
        assertTrue(sql.contains("idx_est_task_created")
                        && sql.contains("idx_est_history_material")
                        && sql.contains("idx_est_history_drawing_file")
                        && sql.contains("idx_est_feedback_occurred"),
                "frequent list and reference queries must have supporting indexes");
    }
}
