package vn.staynest.feature.payment;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;
import vn.staynest.exception.*;
import vn.staynest.feature.booking.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PaymentResultUnitTest {
    final Instant now = Instant.parse("2026-10-30T05:00:00Z");
    final Booking root = mock(Booking.class);
    final BookingRepository bookings = mock(BookingRepository.class);
    final PaymentRepository payments = mock(PaymentRepository.class);
    final BookingDetailRepository details = mock(BookingDetailRepository.class);
    final BookingExpiration expiration = mock(BookingExpiration.class);
    final EntityManager em = mock(EntityManager.class);
    final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    final PaymentResultTransactions service = new PaymentResultTransactions(bookings, payments, details, expiration, em,
            Clock.fixed(now, ZoneOffset.UTC), events);

    Payment fixture() {
        when(root.getId()).thenReturn(1L);
        when(root.getTotalPrice()).thenReturn(BigDecimal.TEN);
        when(root.getCurrency()).thenReturn("VND");
        when(root.getStatus()).thenReturn(Booking.BookingStatus.PENDING);
        when(root.getExpiresAt()).thenReturn(now.plusSeconds(60));
        when(root.getConfirmedPaymentId()).thenReturn(null);
        var p = Payment.pending(root, new PaymentAttemptCommand(1L, Payment.PaymentMethod.VNPAY, "key"), BigDecimal.TEN,
                now.minusSeconds(10));
        ReflectionTestUtils.setField(p, "id", 2L);
        when(payments.findByRequestRef(p.getRequestRef())).thenReturn(Optional.of(p));
        when(bookings.findLockedById(1L)).thenReturn(Optional.of(root));
        when(payments.findAllLockedByBooking_IdOrderByIdAsc(1L)).thenReturn(List.of(p));
        return p;
    }

    VerifiedPaymentResult input(Payment p, VerifiedPaymentResult.Outcome outcome, String ref) {
        return new VerifiedPaymentResult(p.getRequestRef(), Payment.PaymentMethod.VNPAY, BigDecimal.TEN, "VND", outcome,
                ref);
    }

    @Test
    void successLocksRootThenAttemptsRefreshesAndPublishesOneConfirmation() {
        var p = fixture();
        assertEquals(PaymentResultTransactions.Decision.CONFIRMED,
                service.apply(input(p, VerifiedPaymentResult.Outcome.SUCCESS, "tx")));
        var order = inOrder(bookings, payments, em);
        order.verify(payments).findByRequestRef(p.getRequestRef());
        order.verify(bookings).findLockedById(1L);
        order.verify(em).refresh(root);
        order.verify(payments).findAllLockedByBooking_IdOrderByIdAsc(1L);
        order.verify(em).refresh(p);
        assertEquals(Payment.PaymentStatus.SUCCESS, p.getPaymentStatus());
        assertEquals(now, p.getPaidAt());
        verify(root).confirmPaid(p, now);
        verify(events).publishEvent(new BookingPaymentConfirmed(1L, 2L));
        assertEquals(PaymentResultTransactions.Decision.REPLAY,
                service.apply(input(p, VerifiedPaymentResult.Outcome.SUCCESS, "tx")));
        verify(events, times(1)).publishEvent(any(Object.class));
        verifyNoInteractions(expiration);
    }

    @Test
    void mismatchStopsBeforeMutationExpiryOrEvent() {
        var p = fixture();
        var wrong = new VerifiedPaymentResult(p.getRequestRef(), Payment.PaymentMethod.MOMO, BigDecimal.TEN, "VND",
                VerifiedPaymentResult.Outcome.SUCCESS, "tx");
        assertThrows(ResourceConflictException.class, () -> service.apply(wrong));
        assertEquals(Payment.PaymentStatus.PENDING, p.getPaymentStatus());
        verifyNoInteractions(expiration, events);
        verify(payments, never()).flush();
    }

    @Test
    void mismatchedAmountIsNotTrustedEvenAfterVerification() {
        var p = fixture();
        var wrong = new VerifiedPaymentResult(p.getRequestRef(), p.getPaymentMethod(), BigDecimal.ONE, "VND",
                VerifiedPaymentResult.Outcome.SUCCESS, "tx");
        assertThrows(ResourceConflictException.class, () -> service.apply(wrong));
        assertNull(p.getPaidAt());
        verifyNoInteractions(events);
    }

    @Test
    void unknownReferenceDoesNotTakeRootLock() {
        when(payments.findByRequestRef("missing")).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.apply(new VerifiedPaymentResult("missing",
                Payment.PaymentMethod.VNPAY, BigDecimal.TEN, "VND", VerifiedPaymentResult.Outcome.SUCCESS, "tx")));
        verifyNoInteractions(bookings, expiration, events);
    }

    @Test
    void failureIsIdempotentAndLaterSuccessCanStillBeAccepted() {
        var p = fixture();
        assertEquals(PaymentResultTransactions.Decision.FAILED,
                service.apply(input(p, VerifiedPaymentResult.Outcome.FAILED, null)));
        assertNull(p.getPaidAt());
        assertEquals(PaymentResultTransactions.Decision.REPLAY,
                service.apply(input(p, VerifiedPaymentResult.Outcome.FAILED, null)));
        assertEquals(PaymentResultTransactions.Decision.CONFIRMED,
                service.apply(input(p, VerifiedPaymentResult.Outcome.SUCCESS, "real-money")));
        verify(events).publishEvent(new BookingPaymentConfirmed(1L, 2L));
    }

    @Test
    void refundedStatesAndSuccessNeverDowngradeFromFailure() {
        for (var status : List.of(Payment.PaymentStatus.SUCCESS, Payment.PaymentStatus.REFUND_PENDING,
                Payment.PaymentStatus.REFUNDED, Payment.PaymentStatus.REFUND_FAILED)) {
            var p = fixture();
            ReflectionTestUtils.setField(p, "paymentStatus", status);
            ReflectionTestUtils.setField(p, "transactionRef", "tx");
            assertEquals(PaymentResultTransactions.Decision.REPLAY,
                    service.apply(input(p, VerifiedPaymentResult.Outcome.FAILED, null)));
            assertEquals(status, p.getPaymentStatus());
        }
        verifyNoInteractions(events);
    }

    @Test
    void aChangedTransactionReferenceIsRejectedEvenOnReplay() {
        var p = fixture();
        p.recordMoney("original", now, null);
        assertThrows(ResourceConflictException.class,
                () -> service.apply(input(p, VerifiedPaymentResult.Outcome.SUCCESS, "other")));
        assertEquals("original", p.getTransactionRef());
    }

    @Test
    void lateMoneyQueuesFullRefundOnceWithoutRestoringBooking() {
        var p = fixture();
        when(root.getStatus()).thenReturn(Booking.BookingStatus.CANCELLED);
        assertEquals(PaymentResultTransactions.Decision.REFUND_QUEUED,
                service.apply(input(p, VerifiedPaymentResult.Outcome.SUCCESS, "late")));
        assertEquals(Payment.RefundReason.LATE_PAYMENT, p.getRefundReason());
        assertEquals(p.getAmount(), p.getRefundAmount());
        String ref = p.getRefundRef();
        assertNotNull(ref);
        assertEquals(PaymentResultTransactions.Decision.REPLAY,
                service.apply(input(p, VerifiedPaymentResult.Outcome.SUCCESS, "late")));
        assertEquals(ref, p.getRefundRef());
        assertNull(p.getRefundedAt());
        verifyNoInteractions(events);
    }

    @Test
    void duplicateMoneyDoesNotChangeAcceptedPointer() {
        var p = fixture();
        when(root.getStatus()).thenReturn(Booking.BookingStatus.CONFIRMED);
        when(root.getConfirmedPaymentId()).thenReturn(99L);
        assertEquals(PaymentResultTransactions.Decision.REFUND_QUEUED,
                service.apply(input(p, VerifiedPaymentResult.Outcome.SUCCESS, "duplicate")));
        assertEquals(Payment.RefundReason.DUPLICATE_PAYMENT, p.getRefundReason());
        verify(root, never()).confirmPaid(any(), any());
    }

    @Test
    void inconsistentPendingRootFailsClosed() {
        var p = fixture();
        when(root.getConfirmedPaymentId()).thenReturn(99L);
        assertThrows(ResourceConflictException.class,
                () -> service.apply(input(p, VerifiedPaymentResult.Outcome.SUCCESS, "tx")));
        assertNull(p.getPaidAt());
    }

    @Test
    void malformedInternalInputsAreRejectedBeforeDatabase() {
        for (String ref : List.of("", "has space", "\u00e9", "a".repeat(65))) {
            assertThrows(InvalidRequestException.class, () -> new VerifiedPaymentResult(ref,
                    Payment.PaymentMethod.VNPAY, BigDecimal.TEN, "VND", VerifiedPaymentResult.Outcome.SUCCESS, "tx"));
        }
        assertThrows(InvalidRequestException.class, () -> new VerifiedPaymentResult("ref", Payment.PaymentMethod.VNPAY,
                new BigDecimal("1.1"), "VND", VerifiedPaymentResult.Outcome.SUCCESS, "tx"));
        assertThrows(InvalidRequestException.class, () -> new VerifiedPaymentResult("ref", Payment.PaymentMethod.VNPAY,
                BigDecimal.TEN, "USD", VerifiedPaymentResult.Outcome.SUCCESS, "tx"));
        assertThrows(InvalidRequestException.class, () -> new VerifiedPaymentResult("ref", Payment.PaymentMethod.VNPAY,
                BigDecimal.TEN, "VND", VerifiedPaymentResult.Outcome.SUCCESS, null));
        assertThrows(InvalidRequestException.class, () -> service.apply(null));
        verifyNoInteractions(bookings, payments);
    }
}
