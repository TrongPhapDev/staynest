package vn.staynest.feature.payment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import vn.staynest.exception.*;
import vn.staynest.feature.booking.Booking;
import vn.staynest.feature.payment.dto.InitiatePaymentRequest;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PaymentAttemptTest {
    final Instant now = Instant.parse("2026-10-29T06:00:00.123456789Z");
    final PaymentAttemptFactory factory = new PaymentAttemptFactory();

    Booking root() {
        var root = mock(Booking.class);
        when(root.getId()).thenReturn(1L);
        when(root.getStatus()).thenReturn(Booking.BookingStatus.PENDING);
        when(root.getExpiresAt()).thenReturn(now.plusSeconds(900));
        when(root.getCurrency()).thenReturn("VND");
        when(root.getTotalPrice()).thenReturn(new BigDecimal("1500000"));
        return root;
    }

    PaymentAttemptCommand command(String key) {
        return new PaymentAttemptCommand(1L, Payment.PaymentMethod.VNPAY, key);
    }

    @Test
    void hashRepresentsIntentNotKeyOrGeneratedReference() {
        assertEquals(command("Key").requestHash(), command("OtherKey").requestHash());
        assertEquals(64, command("Key").requestHash().length());
        assertNotEquals(command("Key").requestHash(),
                new PaymentAttemptCommand(1L, Payment.PaymentMethod.MOMO, "Key").requestHash());
        assertNotEquals(command("Key").requestHash(),
                new PaymentAttemptCommand(2L, Payment.PaymentMethod.VNPAY, "Key").requestHash());
        assertEquals("Key", command("Key").idempotencyKey());
    }

    @Test
    void commandRejectsInvalidInputAndKeyWithoutTrimming() {
        for (String key : new String[] { null, "", " key", "key ", "a b", "a\n", "đ", "a".repeat(65) }) {
            assertThrows(InvalidRequestException.class, () -> command(key));
        }
        for (Long id : new Long[] { null, 0L, -1L }) {
            assertThrows(InvalidRequestException.class,
                    () -> new PaymentAttemptCommand(id, Payment.PaymentMethod.VNPAY, "key"));
        }
        assertThrows(InvalidRequestException.class, () -> new PaymentAttemptCommand(1L, null, "key"));
        assertThrows(InvalidRequestException.class, () -> PaymentAttemptCommand.from(null, "key"));
        assertEquals(command("key"),
                PaymentAttemptCommand.from(new InitiatePaymentRequest(1L, Payment.PaymentMethod.VNPAY), "key"));
    }

    @Test
    void draftUsesServerMoneyReferenceAndStartsPendingWithoutTouchingBooking() {
        var root = root();
        var first = factory.create(root, command("key"), now);
        var second = factory.create(root, command("key"), now);
        assertEquals(new BigDecimal("1500000"), first.getAmount());
        assertSame(root, first.getBooking());
        assertEquals("VND", first.getCurrency());
        assertEquals(Payment.PaymentStatus.PENDING, first.getPaymentStatus());
        assertEquals(Payment.PaymentMethod.VNPAY, first.getPaymentMethod());
        assertNotEquals(first.getRequestRef(), second.getRequestRef());
        assertEquals(first.getRequestRef(), java.util.UUID.fromString(first.getRequestRef()).toString());
        assertEquals(command("key").requestHash(), first.getRequestHash());
        assertEquals(BigDecimal.ZERO, first.getRefundAmount());
        assertNull(first.getPaidAt());
        assertNull(first.getTransactionRef());
        assertNull(first.getPaymentUrl());
        assertEquals(now.truncatedTo(java.time.temporal.ChronoUnit.MICROS), first.getCreatedAt());
        assertEquals(Booking.BookingStatus.PENDING, root.getStatus());
        assertTrue(java.util.Arrays.stream(Payment.class.getMethods()).noneMatch(m -> m.getName().startsWith("set")));
    }

    @Test
    void dueBoundaryAndEveryNonPendingStateRejectNewAttempt() {
        var root = root();
        assertThrows(ResourceConflictException.class, () -> factory.create(root, command("key"), root.getExpiresAt()));
        assertThrows(ResourceConflictException.class,
                () -> factory.create(root, command("key"), root.getExpiresAt().plusNanos(1)));
        assertNotNull(factory.create(root, command("key"), root.getExpiresAt().minusNanos(1)));
        for (var state : Booking.BookingStatus.values()) {
            if (state != Booking.BookingStatus.PENDING) {
                when(root.getStatus()).thenReturn(state);
                assertThrows(ResourceConflictException.class, () -> factory.create(root, command("key"), now));
            }
        }
    }

    @Test
    void zeroFractionNegativeOverflowOrWrongCurrencyCannotCreatePayment() {
        var root = root();
        for (BigDecimal value : List.of(BigDecimal.ZERO, new BigDecimal("-1"), new BigDecimal("1.1"),
                new BigDecimal("1000000000000000"))) {
            when(root.getTotalPrice()).thenReturn(value);
            assertThrows(InvalidRequestException.class, () -> factory.create(root, command("key"), now));
        }
        when(root.getTotalPrice()).thenReturn(new BigDecimal("999999999999999.00"));
        assertEquals(new BigDecimal("999999999999999"), factory.create(root, command("key"), now).getAmount());
        when(root.getCurrency()).thenReturn("USD");
        assertThrows(InvalidRequestException.class, () -> factory.create(root, command("key"), now));
    }

    @Test
    void wrongOrTransientBookingAndMissingDeadlineFailBeforeDraft() {
        var root = root();
        when(root.getId()).thenReturn(2L);
        assertThrows(InvalidRequestException.class, () -> factory.create(root, command("key"), now));
        when(root.getId()).thenReturn(null);
        assertThrows(InvalidRequestException.class, () -> factory.create(root, command("key"), now));
        when(root.getId()).thenReturn(1L);
        when(root.getExpiresAt()).thenReturn(null);
        assertThrows(ResourceConflictException.class, () -> factory.create(root, command("key"), now));
        assertThrows(InvalidRequestException.class, () -> factory.create(null, command("key"), now));
    }
}
