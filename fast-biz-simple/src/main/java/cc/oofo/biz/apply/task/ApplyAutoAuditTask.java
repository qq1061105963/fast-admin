package cc.oofo.biz.apply.task;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import cc.oofo.biz.apply.service.ApplyService;
import lombok.RequiredArgsConstructor;

/**
 * 备案自动审批 定时任务。
 *
 * <p>周期扫描待审(pending)备案单,对"器具属强检目录 + 已检定完成 + 检定证书在有效期内"的整单
 * 自动审批通过(详见 {@link ApplyService#autoAudit()});不满足保持 pending 转人工。
 *
 * <p>开关 {@code biz.apply.auto-audit.enabled}(默认 true);周期/延迟可配。
 *
 * @author jlqj 重构
 */
@Component
@RequiredArgsConstructor
public class ApplyAutoAuditTask {

    private static final Logger log = LoggerFactory.getLogger(ApplyAutoAuditTask.class);

    private final ApplyService applyService;

    @Value("${biz.apply.auto-audit.enabled:true}")
    private boolean enabled;

    /** 启动后延迟,之后周期执行(默认:启动 90s 后,每 10 分钟一轮) */
    @Scheduled(initialDelayString = "${biz.apply.auto-audit.initial-delay-ms:90000}",
            fixedDelayString = "${biz.apply.auto-audit.fixed-delay-ms:600000}")
    public void run() {
        if (!enabled) {
            return;
        }
        try {
            int n = applyService.autoAudit();
            if (n > 0) {
                log.info("[apply-auto-audit] 自动审批通过 {} 单", n);
            }
        } catch (Exception e) {
            log.warn("[apply-auto-audit] failed: {}", e.getMessage());
        }
    }
}
