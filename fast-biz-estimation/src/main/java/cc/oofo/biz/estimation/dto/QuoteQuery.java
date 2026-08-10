package cc.oofo.biz.estimation.dto;

import cc.oofo.biz.estimation.entity.QuoteTask;
import cc.oofo.framework.core.entity.BaseQuery;
import cc.oofo.framework.core.query.annotation.Operator;
import cc.oofo.framework.core.query.annotation.QueryField;
import cc.oofo.framework.core.query.annotation.ValueType;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = false)
public class QuoteQuery extends BaseQuery<QuoteTask> {
    @QueryField(operator = Operator.LIKE, prop = "task_no")
    private String taskNo;
    @QueryField(operator = Operator.LIKE, prop = "part_no")
    private String partNo;
    @QueryField(operator = Operator.LIKE, prop = "part_name")
    private String partName;
    private String customerOrProject;
    private String quoteType;
    @QueryField(operator = Operator.LIKE, prop = "created_by")
    private String createdBy;
    @QueryField(operator = Operator.BETWEEN, prop = "created_at", type = ValueType.DATE)
    private String[] createdAtRange;
    @QueryField(prop = "analysis_status")
    private String analysisStatus;
    @QueryField(prop = "review_status")
    private String reviewStatus;
}
