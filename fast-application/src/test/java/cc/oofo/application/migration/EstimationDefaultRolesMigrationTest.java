package cc.oofo.application.migration;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

class EstimationDefaultRolesMigrationTest {

    @Test
    void seedsSeparatedBusinessRolesAndProtectsOriginalDrawingDownloads() throws IOException {
        String sql;
        try (var stream = getClass().getResourceAsStream(
                "/db/migration/V116__estimation_default_roles.sql")) {
            assertNotNull(stream, "V116 migration must be packaged");
            sql = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }

        assertTrue(sql.contains("ESTIMATION_QUOTE_OPERATOR"));
        assertTrue(sql.contains("ESTIMATION_PROCESS_ENGINEER"));
        assertTrue(sql.contains("ESTIMATION_QUOTE_REVIEWER"));
        assertTrue(sql.contains("ESTIMATION_MASTER_ADMIN"));
        assertTrue(sql.contains("ESTIMATION_READONLY"));
        assertTrue(sql.contains("estimation:quote:drawing:download"));

        String operator = section(sql, "-- 报价员：", "-- 工艺员：");
        assertTrue(operator.contains("'estimation_quote_add'"));
        assertTrue(operator.contains("'estimation_quote_edit'"));
        assertTrue(operator.contains("'estimation_drawing_download'"));
        assertFalse(operator.contains("'estimation_quote_review'"));
        assertFalse(operator.contains("'estimation_quote_finalize'"));

        String reviewer = section(sql, "-- 报价审核员：", "-- 基础数据管理员：");
        assertTrue(reviewer.contains("'estimation_quote_review'"));
        assertTrue(reviewer.contains("'estimation_quote_finalize'"));
        assertFalse(reviewer.contains("'estimation_quote_edit'"));
        assertFalse(reviewer.contains("'estimation_master_admin'"));

        String readonly = section(sql, "-- 只读查看者", "-- 已有系统管理员");
        assertTrue(readonly.contains("'estimation_root','estimation_quote'"));
        assertFalse(readonly.contains("estimation_drawing_download"));
        assertFalse(readonly.contains("estimation_quote_edit"));
    }

    private static String section(String sql, String start, String end) {
        int from = sql.indexOf(start);
        int to = sql.indexOf(end, from + start.length());
        assertTrue(from >= 0 && to > from, "migration section must exist: " + start);
        return sql.substring(from, to);
    }
}
