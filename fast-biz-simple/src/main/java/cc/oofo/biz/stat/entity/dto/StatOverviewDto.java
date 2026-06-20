package cc.oofo.biz.stat.entity.dto;

import lombok.Data;

/**
 * 首页概览统计
 *
 * @author jlqj 重构
 */
@Data
public class StatOverviewDto {

    /** 机构总数 */
    private Long orgTotal;

    /** 器具总数 */
    private Long meterTotal;

    /** 在用器具数(trans_status=in_use) */
    private Long meterInUse;

    /** 委托单总数 */
    private Long delegateTotal;

    /** 已完检委托数(order_status=completed) */
    private Long delegateCompleted;

    /** 强检申请总数 */
    private Long applyTotal;

    /** 待审核申请数(audit_status=pending) */
    private Long applyPending;

    /** 证书总数 */
    private Long certTotal;

}
