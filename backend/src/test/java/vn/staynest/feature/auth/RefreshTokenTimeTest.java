package vn.staynest.feature.auth;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.*;

@ExtendWith(MockitoExtension.class)
class RefreshTokenTimeTest {
    @Test
    void newTokenStoresUtcWallTimeAndIgnoresLegacyZone() {
        var now = Instant.parse("2026-11-05T01:00:00Z");
        var token = new RefreshToken();
        token.stampUtc(now, now.plus(Duration.ofDays(3)));
        assertTrue(token.isTimestampsUtc());
        assertEquals(LocalDateTime.parse("2026-11-05T01:00:00"), token.getCreatedAt());
        assertEquals(
                now.plus(Duration.ofDays(3)),
                token.expiresAtInstant(ZoneId.of("Asia/Ho_Chi_Minh")));
    }

    @Test
    void legacyTokenKeepsOriginalTimezoneMeaning() {
        var token = new RefreshToken();
        token.setExpiresAt(LocalDateTime.parse("2026-11-05T08:00:00"));
        assertFalse(token.isTimestampsUtc());
        assertEquals(
                Instant.parse("2026-11-05T01:00:00Z"),
                token.expiresAtInstant(ZoneId.of("Asia/Ho_Chi_Minh")));
    }

    @Test
    void timestampsCannotBeRestampedAfterPersistence() {
        var token = new RefreshToken();
        token.setId(1L);
        assertThrows(
                IllegalStateException.class, () -> token.stampUtc(Instant.now(), Instant.now()));
    }
}
