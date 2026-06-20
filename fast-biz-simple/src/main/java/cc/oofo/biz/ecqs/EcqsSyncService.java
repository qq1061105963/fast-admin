package cc.oofo.biz.ecqs;

import java.util.List;

import cc.oofo.biz.delegate.entity.Delegate;

/**
 * E-CQS 出站同步服务(接缝)。
 *
 * <p>当前阶段:完检上报钩子已接入 B6,但默认禁用(jlqj.ecqs.enabled=false),
 * 真正的 SOAP 传输 + 生产凭据 + 触发口径待客户/运维确认(见 doc/migration-design/06-E5)。
 *
 * @author jlqj 重构
 */
public interface EcqsSyncService {

    /**
     * 完检结果上报 E-CQS(老 insertInspMeterInfoService)。
     * 仅对 E-CQS 来源、且 where_from 命中配置触发口径的委托单生效;禁用或不命中时为 no-op。
     *
     * @param delegate 已完检的委托单
     * @param meterIds 本次完检的器具ID(→biz_meter,出站报文用其 ecqs_uuid)
     */
    void reportCompletion(Delegate delegate, List<String> meterIds);
}
