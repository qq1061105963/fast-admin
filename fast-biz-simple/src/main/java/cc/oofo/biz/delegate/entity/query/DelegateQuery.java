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

    @QueryField(operator = Operator.LIKE, prop = "order_no")
    private String orderNo;

    @QueryField(operator = Operator.EQ, prop = "order_status")
    private String orderStatus;

    @QueryField(operator = Operator.EQ, prop = "client_org_id")
    private String clientOrgId;

    @QueryField(operator = Operator.EQ, prop = "veri_org_id")
    private String veriOrgId;

    /**
     * 状态分组(菜单用,Service 展开为 order_status IN):
     * new=新委托单 / processing=受理中 / finished=已完成 / returned=已退回。
     * 角色数据范围:使用单位传 clientOrgId,检校机构传 veriOrgId。
     */
    private String statusGroup;

}
