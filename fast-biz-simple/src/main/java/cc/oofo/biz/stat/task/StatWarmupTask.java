package cc.oofo.biz.stat.task;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import cc.oofo.biz.stat.service.StatService;
import lombok.RequiredArgsConstructor;

/**
 * 统计报表预热任务。
 *
 * <p>定时后台强制重算"全量(scope=ALL)"三维度检定情况汇总并刷新 Redis 缓存,
 * 使超管/全量请求前台永远命中预热缓存(秒级),避开 ~5s 的大表冷聚合。
 * 带数据范围(单位/监管)的请求数据少、本就 ~0.3s,实时查即可,无需预热。
 *
 * <p>预热间隔应小于报表缓存 TTL(默认 5min),避免缓存空窗回落到冷查询。
 *
 * @author jlqj 重构
 */
@Component
@RequiredArgsConstructor
public class StatWarmupTask {

    private static final Logger log = LoggerFactory.getLogger(StatWarmupTask.class);
    private static final List<String> DIMENSIONS = List.of("district", "organization", "meter_name");

    private final StatService statService;

    /** 启动后延迟,之后周期预热(默认:启动 60s 后,每 4 分钟一轮;< 报表缓存 TTL 5min) */
    @Scheduled(initialDelayString = "${biz.stat.warmup.initial-delay-ms:60000}",
            fixedDelayString = "${biz.stat.warmup.fixed-delay-ms:240000}")
    public void warmup() {
        for (String dim : DIMENSIONS) {
            try {
                long t = System.currentTimeMillis();
                statService.refreshFullReport(dim);
                log.info("[stat-warmup] {} refreshed in {}ms", dim, System.currentTimeMillis() - t);
            } catch (Exception e) {
                log.warn("[stat-warmup] {} failed: {}", dim, e.getMessage());
            }
        }
    }
}
