package cc.oofo.biz.confirm.entity.query;

import cc.oofo.biz.delegate.entity.DelegateItem;
import cc.oofo.framework.core.entity.BaseQuery;
import cc.oofo.framework.core.query.annotation.Operator;
import cc.oofo.framework.core.query.annotation.QueryField;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 计量确认查询(基于 biz_delegate_item;待确认/确认记录的差异条件在 Service 里加)
 *
 * @author jlqj 重构
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class ConfirmQuery extends BaseQuery<DelegateItem> {

    @QueryField(operator = Operator.LIKE, prop = "certi_no")
    private String certiNo;

    @QueryField(operator = Operator.EQ, prop = "delegate_id")
    private String delegateId;

    @QueryField(operator = Operator.EQ, prop = "meter_id")
    private String meterId;

    @QueryField(operator = Operator.EQ, prop = "confm_conclusion")
    private String confmConclusion;

}
