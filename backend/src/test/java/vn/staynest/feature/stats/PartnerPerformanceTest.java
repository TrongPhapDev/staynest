package vn.staynest.feature.stats;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import vn.staynest.exception.InvalidRequestException;
import vn.staynest.feature.property.PropertyService;

@ExtendWith(MockitoExtension.class)
class PartnerPerformanceTest {
    @Mock PropertyService properties;
    @Mock EntityManager entityManager;

    private PartnerPerformance service;
    private final LocalDate baseDay = LocalDate.of(2026, 11, 20);

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(Instant.parse("2026-11-26T06:00:00Z"), ZoneOffset.UTC);
        service = new PartnerPerformance(properties, entityManager, fixedClock);
    }

    @Test
    void rejectsEndDateBeforeStartDate() {
        assertThrows(
                InvalidRequestException.class,
                () -> service.report(11L, baseDay, baseDay.minusDays(1)));
        verifyNoInteractions(properties, entityManager);
    }

    @Test
    void rejectsRangeExceeding90Days() {
        assertThrows(
                InvalidRequestException.class,
                () -> service.report(11L, baseDay, baseDay.plusDays(90)));
        verifyNoInteractions(properties, entityManager);
    }

    @Test
    void propagatesOwnershipDenialBeforeQueryingMetrics() {
        when(properties.getOwnedByPartner(99L))
                .thenThrow(new AccessDeniedException("Không có quyền truy cập chỗ nghỉ này"));
        assertThrows(
                AccessDeniedException.class,
                () -> service.report(99L, baseDay, baseDay.plusDays(6)));
        verifyNoInteractions(entityManager);
    }
}
