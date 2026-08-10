package cc.oofo.biz.estimation.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

class EstimationAsyncConfigTest {

    @Test
    void createsBoundedExecutorForDrawingAnalysis() {
        ThreadPoolTaskExecutor executor = (ThreadPoolTaskExecutor) new EstimationAsyncConfig()
                .estimationAnalysisExecutor();
        try {
            assertThat(executor.getThreadNamePrefix()).isEqualTo("estimation-analysis-");
            assertThat(executor.getCorePoolSize()).isEqualTo(2);
            assertThat(executor.getMaxPoolSize()).isEqualTo(4);
            assertThat(executor.getQueueCapacity()).isEqualTo(100);
        } finally {
            executor.shutdown();
        }
    }
}
