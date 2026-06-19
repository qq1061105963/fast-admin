package cc.oofo.biz.apply.entity.query;

import cc.oofo.biz.apply.entity.Apply;
import cc.oofo.framework.core.entity.BaseQuery;
import cc.oofo.framework.core.query.annotation.Operator;
import cc.oofo.framework.core.query.annotation.QueryField;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 强检申请查询
 *
 * @author jlqj 重构
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class ApplyQuery extends BaseQuery<Apply> {

    @QueryField(operator = Operator.LIKE)
    private String applyNo;

    @QueryField(operator = Operator.EQ)
    private String auditStatus;

    @QueryField(operator = Operator.EQ)
    private String applyOrgId;

    @QueryField(operator = Operator.EQ)
    private String institId;

}
