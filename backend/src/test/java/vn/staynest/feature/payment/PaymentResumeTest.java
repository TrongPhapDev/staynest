package vn.staynest.feature.payment;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.time.*;
import java.util.*;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import vn.staynest.feature.booking.*;
import vn.staynest.feature.user.User;
import vn.staynest.exception.ResourceNotFoundException;

class PaymentResumeTest {
    final BookingReadAccess access = mock(BookingReadAccess.class);
    final BookingRepository bookings = mock(BookingRepository.class);
    final PaymentRepository payments = mock(PaymentRepository.class);
    final BookingDetailRepository details = mock(BookingDetailRepository.class);
    final BookingExpiration expiration = mock(BookingExpiration.class);
    final Booking root = mock(Booking.class);
    final User actor = mock(User.class);
    final Instant now = Instant.parse("2026-11-02T12:00:00Z");
    PaymentInitiationTransactions transactions() {
        when(access.actor(true)).thenReturn(actor);
        when(actor.getId()).thenReturn(1L);
        when(actor.getRole()).thenReturn(User.UserRole.GUEST);
        when(root.getUser()).thenReturn(actor);
        when(root.getId()).thenReturn(5L);
        when(root.getStatus()).thenReturn(Booking.BookingStatus.PENDING);
        when(root.getExpiresAt()).thenReturn(now.plusSeconds(100));
        when(bookings.findById(5L)).thenReturn(Optional.of(root));
        when(bookings.findLockedById(5L)).thenReturn(Optional.of(root));
        return new PaymentInitiationTransactions(access, bookings, payments, details, expiration,
                mock(PaymentAttemptFactory.class), mock(EntityManager.class), Clock.fixed(now, ZoneOffset.UTC));
    }
    @Test
    void returnsExistingUrlWithoutCreatingAttempt() {
        var tx = transactions();
        var payment = mock(Payment.class);
        when(payment.getPaymentStatus()).thenReturn(Payment.PaymentStatus.PENDING);
        when(payment.getPaymentUrl()).thenReturn("https://sandbox.vnpayment.vn/existing");
        when(payments.findAllLockedByBooking_IdOrderByIdAsc(5L)).thenReturn(List.of(payment));
        var result = tx.resume(5L);
        assertEquals("https://sandbox.vnpayment.vn/existing", result.response().paymentUrl());
        assertFalse(result.created());
        assertFalse(result.callGateway());
        verify(payments, never()).saveAndFlush(any());
    }
    @Test
    void hidesOtherOwnersBooking() {
        var tx = transactions();
        var other = mock(User.class);
        when(other.getId()).thenReturn(2L);
        when(root.getUser()).thenReturn(other);
        assertThrows(ResourceNotFoundException.class, () -> tx.resume(5L));
        verifyNoInteractions(payments);
    }
    @Test
    void expiresBeforeResuming() {
        var tx = transactions();
        when(root.getExpiresAt()).thenReturn(now.minusSeconds(1));
        doAnswer(call -> { when(root.getStatus()).thenReturn(Booking.BookingStatus.EXPIRED); return null; })
                .when(expiration).expireLocked(eq(root), anyList());
        when(details.findAllByBooking_IdOrderByStayDateAsc(5L)).thenReturn(List.of());
        when(payments.findAllLockedByBooking_IdOrderByIdAsc(5L)).thenReturn(List.of());
        assertEquals(PaymentInitiationTransactions.Rejection.STATE, tx.resume(5L).rejection());
        verify(expiration).expireLocked(root, List.of());
    }
}
