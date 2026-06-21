package cc.oofo.biz.org.entity.query;

import cc.oofo.biz.org.entity.Org;
import cc.oofo.framework.core.entity.BaseQuery;
import cc.oofo.framework.core.query.annotation.Operator;
import cc.oofo.framework.core.query.annotation.QueryField;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 机构查询
 *
 * @author jlqj 重构
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class OrgQuery extends BaseQuery<Org> {

    @QueryField(operator = Operator.LIKE)
    private String name;

    @QueryField(operator = Operator.LIKE, prop = "org_code")
    private String orgCode;

    @QueryField(operator = Operator.EQ, prop = "area_code")
    private String areaCode;

    @QueryField(operator = Operator.EQ, prop = "audit_status")
    private String auditStatus;

    @QueryField(operator = Operator.EQ)
    private String pid;

    @QueryField(operator = Operator.EQ, prop = "is_instit")
    private Boolean isInstit;

}
