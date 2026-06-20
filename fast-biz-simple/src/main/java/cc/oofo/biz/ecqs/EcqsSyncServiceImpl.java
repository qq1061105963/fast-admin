package cc.oofo.biz.ecqs;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import cc.oofo.biz.delegate.entity.Delegate;
import cc.oofo.biz.ecqs.config.EcqsProperties;
import lombok.RequiredArgsConstructor;

/**
 * E-CQS 出站同步 — 默认实现(禁用态安全 no-op)。
 *
 * <p>替代老系统 SynchronizationUtil 的 @PostConstruct static 拷贝 + 手动 new 反模式,改标准 DI。
 * SOAP 传输尚未接入(待 WSDL/凭据/口径),命中触发时记录待上报日志,不抛异常、不阻断完检事务。
 *
 * @author jlqj 重构
 */
@Service
@RequiredArgsConstructor
public class EcqsSyncServiceImpl implements EcqsSyncService {

    private static final Logger log = LoggerFactory.getLogger(EcqsSyncServiceImpl.class);

    private final EcqsProperties props;

    @Override
    public void reportCompletion(Delegate delegate, List<String> meterIds) {
        if (delegate == null || meterIds == null || meterIds.isEmpty()) {
            return;
        }
        if (!props.isEnabled()) {
            log.debug("[E-CQS] 已禁用(jlqj.ecqs.enabled=false),跳过完检上报 order={}", delegate.getOrderNo());
            return;
        }
        // 触发口径:老代码写死 where_from=="3"(待客户确认是否应为 5/6),配置化
        Set<String> triggers = Arrays.stream((props.getCompleteTrigger() == null ? "" : props.getCompleteTrigger()).split(","))
                .map(String::trim).filter(StringUtils::hasText).collect(Collectors.toSet());
        if (!triggers.contains(delegate.getWhereFrom())) {
            log.debug("[E-CQS] order={} where_from={} 不在触发口径{},跳过", delegate.getOrderNo(), delegate.getWhereFrom(), triggers);
            return;
        }
        // TODO(E5):构建 InspMeterInfo(器具用 biz_meter.ecqs_uuid、证书信息),调 insertInspMeterInfoService(SOAP)。
        //   - 失败处理:与客户确认是否保留老"失败回滚完检"的强一致(建议拆为可重试异步上报)。
        //   - 报文规则见 doc06 §6 / 梳理 §5.4;码值翻译用 ecqs.enums.*。
        log.warn("[E-CQS] 完检上报触发(order={}, {}件器具)但 SOAP 传输未接入,待 WSDL/凭据/口径就绪。meterIds={}",
                delegate.getOrderNo(), meterIds.size(), meterIds);
    }

    // ==================== 易错点工具(原样保留,迁移回归必测) ====================

    /**
     * §5.6 trim 防御:E-CQS 返回常被双引号包裹。仅当首尾**都是**引号才剥离,否则原样返回。
     * (老代码 bug 是无条件砍首尾各一字符,git 已修复;迁移必带此防御。)
     */
    public static String trimEcqsJson(String raw) {
        if (raw == null || raw.length() < 2) {
            return raw;
        }
        if (raw.charAt(0) == '"' && raw.charAt(raw.length() - 1) == '"') {
            return raw.substring(1, raw.length() - 1);
        }
        return raw;
    }

    /**
     * §5.5 回执"非标准成功"特判:E-CQS 成功时不返回标准 JSON,而是纯文本。
     * 含"入信息成功"或"器具已预约受理"(原文末字"理"被截断)即视为成功。
     */
    public static boolean isReceiptSuccessText(String resp) {
        if (resp == null) {
            return false;
        }
        return resp.contains("入信息成功") || resp.contains("器具已预约受理");
    }
}
