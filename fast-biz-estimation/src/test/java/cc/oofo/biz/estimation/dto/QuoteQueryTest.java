package cc.oofo.biz.estimation.dto;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class QuoteQueryTest {

    @Test
    void appliesAnalysisAndReviewStatusFilters() {
        QuoteQuery query = new QuoteQuery();
        query.setTaskNo("EST-001");
        query.setPartNo("P-001");
        query.setPartName("连接板");
        query.setAnalysisStatus("ANALYZED");
        query.setReviewStatus("PENDING_REVIEW");

        String sql = query.getQueryWrapper().getCustomSqlSegment();

        assertThat(sql).contains("task_no", "part_no", "part_name", "analysis_status", "review_status")
                .doesNotContain("taskNo", "partNo", "partName");
        assertThat(query.getQueryWrapper().getParamNameValuePairs().values())
                .contains("%EST-001%", "%P-001%", "%连接板%", "ANALYZED", "PENDING_REVIEW");
    }
}
