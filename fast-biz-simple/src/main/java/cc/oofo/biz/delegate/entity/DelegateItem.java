package cc.oofo.biz.delegate.entity;

import java.util.Date;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;

import cc.oofo.framework.core.entity.BaseEntity;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

/**
 * 检定委托明细(由老 t_jdelegatedetails 迁移而来)
 *
 * @author jlqj 重构
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@TableName("biz_delegate_item")
public class DelegateItem extends BaseEntity<DelegateItem> {

    /** 委托单(→biz_delegate) */
    private String delegateId;

    /** 器具(→biz_meter) */
    private String meterId;

    /** 明细状态(dict:delegate_detail_status,←IsAccepted) */
    private String detailStatus;

    /** 收货核对状态(dict:receive_status,←IsReceived) */
    private String receiveStatus;

    /** 核对人(→sys_user,暂存老id) */
    private String receivedMan;

    /** 核对时间 */
    private Date receivedTime;

    /** 检校开始日期 */
    private Date caliStartDate;

    /** 检校完成日期 */
    private Date caliCpltDate;

    /** 检校结论原文(脏数据,不转码) */
    private String caliRstText;

    /** 计量确认结论(dict:verify_conclusion) */
    private String confmConclusion;

    /** 证书编号 */
    private String certiNo;

    /** 证书有效期 */
    private Date validDate;

    /** 检定人(暂存老id) */
    private String tester;

    /** 核验人(暂存老id) */
    private String checker;

    /** 计量确认人(暂存老id) */
    private String confmMan;

    /** 计量确认依据说明(老 D 侧 ConfmInstr) */
    private String confmInstr;

    /** 处理人(老 D 侧 HandleMan) */
    private String handleMan;

    /** 处理日期(老 D 侧 HandleDate) */
    private Date handleDate;

    /** 处理意见(老 D 侧 HandleInstr) */
    private String handleInstr;

    /** 数据来源 */
    private String whereFrom;

    /** 器具名称(列表展示,非持久;C7 明细 join) */
    @TableField(exist = false)
    private String meterName;

    /** 器具型号(列表展示,非持久) */
    @TableField(exist = false)
    private String meterModel;

    /** 器具出厂编号(列表展示,非持久) */
    @TableField(exist = false)
    private String meterFacCode;

}
