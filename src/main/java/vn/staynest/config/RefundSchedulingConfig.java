package vn.staynest.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.*;
import org.springframework.scheduling.annotation.*;
import vn.staynest.feature.payment.RefundDispatchWorker;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = "app.payment.refund.enabled", havingValue = "true")
public class RefundSchedulingConfig {
    @Bean
    RefundTick refundDispatchTick(RefundDispatchWorker worker,
            @Value("${app.payment.refund.batch-size:20}") int batchSize,
            @Value("${app.payment.refund.delay-ms:60000}") long delayMs,
            @Value("${app.payment.refund.initial-delay-ms:60000}") long initialDelayMs) {
        if (batchSize < 1 || batchSize > 200 || delayMs < 1000 || initialDelayMs < 0) {
            throw new IllegalArgumentException("Invalid refund scheduling configuration");
        }
        return new RefundTick(worker, batchSize);
    }

    public static class RefundTick {
        private final RefundDispatchWorker worker;
        private final int limit;

        RefundTick(RefundDispatchWorker worker, int limit) {
            this.worker = worker;
            this.limit = limit;
        }

        @Scheduled(fixedDelayString = "${app.payment.refund.delay-ms:60000}", initialDelayString = "${app.payment.refund.initial-delay-ms:60000}")
        public void tick() {
            worker.runBatch(limit);
        }
    }
}
