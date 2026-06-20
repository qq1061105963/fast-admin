package cc.oofo.biz.dept.entity.query;

import cc.oofo.biz.dept.entity.Dept;
import cc.oofo.framework.core.entity.BaseQuery;
import cc.oofo.framework.core.query.annotation.Operator;
import cc.oofo.framework.core.query.annotation.QueryField;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 业务部门查询
 *
 * @author jlqj 重构
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class DeptQuery extends BaseQuery<Dept> {

    @QueryField(operator = Operator.LIKE)
    private String name;

    @QueryField(operator = Operator.EQ)
    private String orgId;

    @QueryField(operator = Operator.EQ)
    private String pid;

    @QueryField(operator = Operator.EQ)
    private Boolean isResponDept;

}
