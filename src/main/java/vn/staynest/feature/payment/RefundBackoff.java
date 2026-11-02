package vn.staynest.feature.payment;

import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class RefundBackoff {
    private final long initialSeconds, maxSeconds;

    public RefundBackoff(@Value("${app.payment.refund.initial-backoff-seconds:60}") long initialSeconds,
            @Value("${app.payment.refund.max-backoff-seconds:3600}") long maxSeconds) {
        if (initialSeconds < 1 || maxSeconds < initialSeconds || maxSeconds > 86400) {
            throw new IllegalArgumentException("Refund backoff must be 1 <= initial <= max <= 86400 seconds");
        }
        this.initialSeconds = initialSeconds;
        this.maxSeconds = maxSeconds;
    }

    public Instant next(Instant now, int attempt) {
        if (attempt < 1) {
            throw new IllegalArgumentException("Refund attempt must be positive");
        }
        return now.plusSeconds(Math.min(maxSeconds, initialSeconds * (1L << Math.min(30, attempt - 1))));
    }
}
