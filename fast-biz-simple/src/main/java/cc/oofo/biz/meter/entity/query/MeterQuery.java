package cc.oofo.biz.meter.entity.query;

import cc.oofo.biz.meter.entity.Meter;
import cc.oofo.framework.core.entity.BaseQuery;
import cc.oofo.framework.core.query.annotation.Operator;
import cc.oofo.framework.core.query.annotation.QueryField;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 器具台账查询
 *
 * @author jlqj 重构
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class MeterQuery extends BaseQuery<Meter> {

    @QueryField(operator = Operator.LIKE)
    private String metCode;

    @QueryField(operator = Operator.LIKE)
    private String name;

    @QueryField(operator = Operator.EQ)
    private String orgId;

    @QueryField(operator = Operator.EQ)
    private String transStatus;

    @QueryField(operator = Operator.EQ)
    private String strgFlag;

    @QueryField(operator = Operator.EQ)
    private String categoryCode;

    @QueryField(operator = Operator.EQ)
    private String veriOrgId;

}
