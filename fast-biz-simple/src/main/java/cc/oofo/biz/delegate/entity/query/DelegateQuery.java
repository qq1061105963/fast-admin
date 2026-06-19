package cc.oofo.biz.delegate.entity.query;

import cc.oofo.biz.delegate.entity.Delegate;
import cc.oofo.framework.core.entity.BaseQuery;
import cc.oofo.framework.core.query.annotation.Operator;
import cc.oofo.framework.core.query.annotation.QueryField;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 检定委托查询
 *
 * @author jlqj 重构
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class DelegateQuery extends BaseQuery<Delegate> {

    @QueryField(operator = Operator.LIKE)
    private String orderNo;

    @QueryField(operator = Operator.EQ)
    private String orderStatus;

    @QueryField(operator = Operator.EQ)
    private String clientOrgId;

    @QueryField(operator = Operator.EQ)
    private String veriOrgId;

}
