package vn.staynest.feature.booking;

import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import vn.staynest.exception.ResourceConflictException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BookingRefundCalculatorTest {
    final Instant deadline = Instant.parse("2026-11-01T07:00:00Z");

    BookingPolicySnapshot snapshot(boolean refundable, int hours, String penalty) {
        var p = mock(BookingPolicySnapshot.class);
        when(p.isRefundable()).thenReturn(refundable);
        when(p.getFreeCancelBeforeHours()).thenReturn(hours);
        when(p.getPenaltyPercent()).thenReturn(new BigDecimal(penalty));
        when(p.getFreeCancelDeadlineAt()).thenReturn(hours > 0 ? deadline : null);
        return p;
    }

    @Test
    void beforeDeadlineRefundsFullAmountButEqualityUsesPenalty() {
        var p = snapshot(true, 24, "20.50");
        var amount = new BigDecimal("1500000");
        assertEquals(amount, BookingRefundCalculator.calculate(p, amount, deadline.minusNanos(1)));
        assertEquals(new BigDecimal("1192500"), BookingRefundCalculator.calculate(p, amount, deadline));
    }

    @Test
    void zeroHoursDoesNotAccidentallyGrantFreeCancellation() {
        assertEquals(new BigDecimal("795"), BookingRefundCalculator.calculate(snapshot(true, 0, "20.50"),
                new BigDecimal("1000"), deadline.minusSeconds(10000)));
    }

    @Test
    void nonRefundableIsZeroEvenBeforeFreeDeadline() {
        assertEquals(BigDecimal.ZERO,
                BookingRefundCalculator.calculate(snapshot(false, 24, "0"), BigDecimal.TEN, deadline.minusSeconds(1)));
    }

    @Test
    void halfDongRoundsUpAndRefundNeverExceedsPaidAmount() {
        assertEquals(BigDecimal.ONE,
                BookingRefundCalculator.calculate(snapshot(true, 0, "50"), BigDecimal.ONE, deadline));
        assertEquals(BigDecimal.ZERO,
                BookingRefundCalculator.calculate(snapshot(true, 0, "100"), BigDecimal.TEN, deadline));
        assertEquals(BigDecimal.TEN,
                BookingRefundCalculator.calculate(snapshot(true, 0, "0"), BigDecimal.TEN, deadline));
    }

    @Test
    void zeroPriceRefundIsZero() {
        assertEquals(BigDecimal.ZERO,
                BookingRefundCalculator.calculate(snapshot(true, 24, "20.50"), BigDecimal.ZERO, deadline));
    }

    @Test
    void missingOrCorruptSnapshotFailsClosed() {
        assertThrows(ResourceConflictException.class,
                () -> BookingRefundCalculator.calculate(null, BigDecimal.TEN, deadline));
        for (String penalty : new String[] { "-1", "101", "20.501" }) {
            assertThrows(ResourceConflictException.class,
                    () -> BookingRefundCalculator.calculate(snapshot(true, 24, penalty), BigDecimal.TEN, deadline));
        }
        var p = snapshot(true, 24, "20");
        when(p.getFreeCancelDeadlineAt()).thenReturn(null);
        assertThrows(ResourceConflictException.class,
                () -> BookingRefundCalculator.calculate(p, BigDecimal.TEN, deadline));
    }
}
