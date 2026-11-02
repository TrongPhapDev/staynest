package vn.staynest.feature.payment;

import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import vn.staynest.exception.ResourceConflictException;
import vn.staynest.feature.booking.Booking;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CancellationRefundTest {
    Payment payment() {
        return Payment.pending(mock(Booking.class), new PaymentAttemptCommand(1L, Payment.PaymentMethod.VNPAY, "key"),
                BigDecimal.TEN, Instant.now());
    }

    @Test
    void positiveRefundCreatesStableIntentAndNeverMarksMoneyReturned() {
        var p = payment();
        p.recordMoney("tx", Instant.now(), null);
        p.requestCancellationRefund(new BigDecimal("8"));
        assertEquals(Payment.PaymentStatus.REFUND_PENDING, p.getPaymentStatus());
        assertEquals(new BigDecimal("8"), p.getRefundAmount());
        assertEquals(Payment.RefundReason.GUEST_CANCELLATION, p.getRefundReason());
        assertNotNull(p.getRefundRef());
        assertNull(p.getRefundedAt());
        String ref = p.getRefundRef();
        assertThrows(ResourceConflictException.class, () -> p.requestCancellationRefund(BigDecimal.ONE));
        assertEquals(ref, p.getRefundRef());
    }

    @Test
    void zeroRefundLeavesSuccessWithoutRefundReference() {
        var p = payment();
        p.recordMoney("tx", Instant.now(), null);
        p.requestCancellationRefund(BigDecimal.ZERO);
        assertEquals(Payment.PaymentStatus.SUCCESS, p.getPaymentStatus());
        assertNull(p.getRefundRef());
        assertNull(p.getRefundReason());
    }

    @Test
    void pendingOrInvalidAmountCannotQueueRefund() {
        var p = payment();
        assertThrows(ResourceConflictException.class, () -> p.requestCancellationRefund(BigDecimal.ONE));
        p.recordMoney("tx", Instant.now(), null);
        for (var amount : new BigDecimal[] { null, new BigDecimal("-1"), new BigDecimal("11"),
                new BigDecimal("1.1") }) {
            assertThrows(ResourceConflictException.class, () -> p.requestCancellationRefund(amount));
        }
        assertEquals(Payment.PaymentStatus.SUCCESS, p.getPaymentStatus());
        assertNull(p.getRefundRef());
    }
}
