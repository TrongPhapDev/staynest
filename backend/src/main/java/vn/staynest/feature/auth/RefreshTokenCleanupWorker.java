package vn.staynest.feature.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.*;

@Component
@ConditionalOnProperty(name = "app.auth.cleanup.enabled", havingValue = "true")
public class RefreshTokenCleanupWorker {
    private final RefreshTokenRepository tokens;
    private final RefreshTokenCleanup cleanup;
    private final Clock clock;
    private final int days, batch;
    private final ZoneId legacyZone;

    public RefreshTokenCleanupWorker(
            RefreshTokenRepository tokens,
            RefreshTokenCleanup cleanup,
            Clock clock,
            @Value("${app.auth.cleanup.retention-days:30}") int days,
            @Value("${app.auth.cleanup.batch-size:100}") int batch,
            @Value("${app.auth.legacy-zone:}") String legacyZone) {
        this.legacyZone = legacyZone.isBlank() ? ZoneId.systemDefault() : ZoneId.of(legacyZone);
        if (days < 30 || batch < 1 || batch > 500)
            throw new IllegalArgumentException("Invalid refresh cleanup retention/batch");
        this.tokens = tokens;
        this.cleanup = cleanup;
        this.clock = clock;
        this.days = days;
        this.batch = batch;
    }

    @Scheduled(
            fixedDelayString = "${app.auth.cleanup.delay-ms:86400000}",
            initialDelayString = "${app.auth.cleanup.initial-delay-ms:60000}")
    public void run() {
        var cutoff = clock.instant().minus(Duration.ofDays(days));
        var candidatesBefore = LocalDateTime.ofInstant(cutoff, ZoneOffset.MAX);
        for (var token :
                tokens.findByExpiresAtBeforeOrderByIdAsc(
                        candidatesBefore, PageRequest.of(0, batch))) {
            try {
                cleanup.purge(token.getId(), cutoff, legacyZone);
            } catch (RuntimeException ex) {
                org.slf4j.LoggerFactory.getLogger(getClass())
                        .warn("Token cleanup deferred for row {}", token.getId());
            }
        }
    }
}
