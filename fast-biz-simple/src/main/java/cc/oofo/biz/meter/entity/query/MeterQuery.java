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

    @QueryField(operator = Operator.LIKE, prop = "met_code")
    private String metCode;

    @QueryField(operator = Operator.LIKE)
    private String name;

    @QueryField(operator = Operator.EQ, prop = "org_id")
    private String orgId;

    @QueryField(operator = Operator.EQ, prop = "trans_status")
    private String transStatus;

    @QueryField(operator = Operator.EQ, prop = "strg_flag")
    private String strgFlag;

    @QueryField(operator = Operator.EQ, prop = "category_code")
    private String categoryCode;

    @QueryField(operator = Operator.EQ, prop = "veri_org_id")
    private String veriOrgId;

}
