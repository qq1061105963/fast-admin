package cc.oofo.biz.estimation.service;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class AnalysisRecoveryRunner {
    private final QuoteAnalysisService analysisService;

    @EventListener(ApplicationReadyEvent.class)
    public void recoverInterruptedAnalyses() {
        int recovered = analysisService.recoverInterruptedAnalyses();
        if (recovered > 0) {
            log.warn("已将 {} 个因服务重启中断的图纸分析任务标记为可重试", recovered);
        }
    }
}
