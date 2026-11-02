package vn.staynest.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.*;
import org.springframework.scheduling.annotation.*;
import vn.staynest.feature.booking.BookingExpiryWorker;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = "app.booking.expiry.enabled", havingValue = "true", matchIfMissing = true)
public class BookingExpirySchedulingConfig {
    @Bean
    ExpiryTick bookingExpiryTick(BookingExpiryWorker worker,
            @Value("${app.booking.expiry.batch-size:50}") int batchSize,
            @Value("${app.booking.expiry.delay-ms:60000}") long delayMs,
            @Value("${app.booking.expiry.initial-delay-ms:60000}") long initialDelayMs) {
        if (batchSize < 1 || batchSize > 200) {
            throw new IllegalArgumentException("Expiry batch must be 1..200");
        }
        if (delayMs < 1000 || initialDelayMs < 0) {
            throw new IllegalArgumentException("Expiry delay must be >=1000 ms; initial delay >=0");
        }
        return new ExpiryTick(worker, batchSize);
    }

    public static class ExpiryTick {
        private final BookingExpiryWorker worker;
        private final int batchSize;

        ExpiryTick(BookingExpiryWorker worker, int batchSize) {
            this.worker = worker;
            this.batchSize = batchSize;
        }

        @Scheduled(fixedDelayString = "${app.booking.expiry.delay-ms:60000}", initialDelayString = "${app.booking.expiry.initial-delay-ms:60000}")
        public void tick() {
            worker.runBatch(batchSize);
        }
    }
}
