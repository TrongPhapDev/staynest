package vn.staynest.feature.booking;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.*;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.staynest.exception.*;
import vn.staynest.feature.payment.*;
import static org.junit.jupiter.api.Assertions.*;

   
                                                                               
   
@AutoConfigureMockMvc
@Import({ BookingControllerIntegrationTest.ClockConfig.class, vn.staynest.support.JdbcTestHooks.class,
        PaymentInitiationMySqlIntegrationTest.GatewayConfig.class,
        PaymentResultMySqlIntegrationTest.EventConfig.class })
@org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named = "STAYNEST_MYSQL_TEST_URL", matches = ".+")
class PaymentResultMySqlIntegrationTest extends AcceptedPaymentMySqlIntegrationTest {
    static class CommittedEvents {
        final List<BookingPaymentConfirmed> values = new CopyOnWriteArrayList<>();

        @TransactionalEventListener
        public void confirmed(BookingPaymentConfirmed event) {
            values.add(event);
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class EventConfig {
        @Bean
        CommittedEvents committedPaymentEvents() {
            return new CommittedEvents();
        }
    }

    @Autowired
    PaymentResultTransactions results;
    @Autowired
    CommittedEvents events;

    @Override
    @BeforeEach
    void fixture() {
        super.fixture();
        events.values.clear();
    }

    VerifiedPaymentResult success(Payment p, String ref) {
        return new VerifiedPaymentResult(p.getRequestRef(), p.getPaymentMethod(), p.getAmount(), p.getCurrency(),
                VerifiedPaymentResult.Outcome.SUCCESS, ref);
    }

    VerifiedPaymentResult failure(Payment p) {
        return new VerifiedPaymentResult(p.getRequestRef(), p.getPaymentMethod(), p.getAmount(), p.getCurrency(),
                VerifiedPaymentResult.Outcome.FAILED, null);
    }

    Payment loaded(Payment p) {
        return payments.findById(p.getId()).orElseThrow();
    }

    void heldOnce() {
        stock().forEach(row -> {
            assertEquals(4, row.getRoomsAvailable());
            assertEquals(1L, row.getVersion());
        });
    }

    void confirmed(Long id, Payment p) {
        var root = bookings.findById(id).orElseThrow();
        assertEquals(Booking.BookingStatus.CONFIRMED, root.getStatus());
        assertEquals(p.getId(), root.getConfirmedPaymentId());
        assertNull(root.getExpiresAt());
        assertEquals(Payment.PaymentStatus.SUCCESS, loaded(p).getPaymentStatus());
        heldOnce();
    }

    @Test
    void verifiedSuccessConfirmsCommitsPointerAndPublishesAfterCommitWithoutReservingAgain() {
        Long id = order("result-success");
        var p = attempt(id, "p", Payment.PaymentMethod.VNPAY);
        assertEquals(PaymentResultTransactions.Decision.CONFIRMED, results.apply(success(p, "tx-success")));
        confirmed(id, p);
        assertEquals(1, events.values.size());
        assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
        assertEquals(p.getId(), history(actor, id, 0, 10).acceptedPaymentId());
        assertTrue(gateway.calls.isEmpty());
    }

    @Test
    void successAndFailureReplaysPreserveFirstPaidAtPointerAndSingleEvent() {
        Long id = order("result-replay");
        var p = attempt(id, "p", Payment.PaymentMethod.VNPAY);
        results.apply(success(p, "tx-replay"));
        Instant paid = loaded(p).getPaidAt();
        clock.time.set(clock.instant().plusSeconds(20));
        assertEquals(PaymentResultTransactions.Decision.REPLAY, results.apply(success(p, "tx-replay")));
        assertEquals(PaymentResultTransactions.Decision.REPLAY, results.apply(failure(p)));
        confirmed(id, p);
        assertEquals(paid, loaded(p).getPaidAt());
        assertEquals(1, events.values.size());
    }

    @Test
    void failedThenSuccessStillReflectsRealMoneyAndFreesPendingSlot() {
        Long id = order("result-failed-success");
        var p = attempt(id, "p", Payment.PaymentMethod.VNPAY);
        assertEquals(PaymentResultTransactions.Decision.FAILED, results.apply(failure(p)));
        assertNull(loaded(p).getActiveBookingId());
        assertNull(loaded(p).getPaidAt());
        assertEquals(Booking.BookingStatus.PENDING, state(id));
        assertEquals(PaymentResultTransactions.Decision.REPLAY, results.apply(failure(p)));
        results.apply(success(p, "tx-recovered"));
        confirmed(id, p);
    }

    @Test
    void twoAttemptsReceiveMoneyOnlyOneAcceptedAndOtherFullRefundWithStableReference() {
        Long id = order("result-two-attempts");
        var first = attempt(id, "first", Payment.PaymentMethod.VNPAY);
        results.apply(failure(first));
        var second = attempt(id, "second", Payment.PaymentMethod.VNPAY);
        results.apply(success(first, "tx-first"));
        assertEquals(PaymentResultTransactions.Decision.REFUND_QUEUED, results.apply(success(second, "tx-second")));
        var refund = loaded(second);
        assertEquals(Payment.PaymentStatus.REFUND_PENDING, refund.getPaymentStatus());
        assertEquals(Payment.RefundReason.DUPLICATE_PAYMENT, refund.getRefundReason());
        assertEquals(refund.getAmount(), refund.getRefundAmount());
        assertNotNull(refund.getRefundRef());
        assertNull(refund.getRefundedAt());
        String ref = refund.getRefundRef();
        Instant paid = refund.getPaidAt();
        clock.time.set(clock.instant().plusSeconds(5));
        results.apply(success(second, "tx-second"));
        results.apply(failure(second));
        assertEquals(ref, loaded(second).getRefundRef());
        assertEquals(paid, loaded(second).getPaidAt());
        confirmed(id, first);
        assertEquals(1, events.values.size());
        assertTrue(gateway.calls.isEmpty());
    }

    @Test
    void exactDeadlineExpiresAndQueuesLateRefundAtomicallyAndOnlyOnce() {
        Long id = order("result-deadline");
        var p = attempt(id, "p", Payment.PaymentMethod.VNPAY);
        clock.time.set(bookings.findById(id).orElseThrow().getExpiresAt());
        assertEquals(PaymentResultTransactions.Decision.REFUND_QUEUED, results.apply(success(p, "tx-due")));
        assertEquals(Booking.BookingStatus.EXPIRED, state(id));
        released(5);
        assertNull(accepted(id));
        assertEquals(Payment.RefundReason.LATE_PAYMENT, loaded(p).getRefundReason());
        assertEquals(p.getAmount(), loaded(p).getRefundAmount());
        results.apply(success(p, "tx-due"));
        worker.runBatch(50);
        released(5);
        assertTrue(events.values.isEmpty());
    }

    @Test
    void successAfterCancellationOrExpiryDoesNotResurrectBooking() {
        Long id = order("result-cancelled");
        var p = attempt(id, "p", Payment.PaymentMethod.VNPAY);
        cancel(actor, id, "Changed plans");
        results.apply(success(p, "tx-cancelled"));
        assertEquals(Booking.BookingStatus.CANCELLED, state(id));
        assertNull(accepted(id));
        released(5);
        assertEquals(Payment.RefundReason.LATE_PAYMENT, loaded(p).getRefundReason());
        assertTrue(events.values.isEmpty());
    }

    @Test
    void wrongAmountMethodAndChangedTransactionNeverMutateEvenWhenBookingIsDue() {
        Long id = order("result-invalid");
        var p = attempt(id, "p", Payment.PaymentMethod.VNPAY);
        clock.time.set(bookings.findById(id).orElseThrow().getExpiresAt());
        assertThrows(ResourceConflictException.class, () -> results.apply(new VerifiedPaymentResult(p.getRequestRef(),
                p.getPaymentMethod(), java.math.BigDecimal.ONE, "VND", VerifiedPaymentResult.Outcome.SUCCESS, "tx")));
        assertThrows(ResourceConflictException.class, () -> results.apply(new VerifiedPaymentResult(p.getRequestRef(),
                Payment.PaymentMethod.MOMO, p.getAmount(), "VND", VerifiedPaymentResult.Outcome.SUCCESS, "tx")));
        assertEquals(Booking.BookingStatus.PENDING, state(id));
        heldOnce();
        assertNull(loaded(p).getPaidAt());
        results.apply(success(p, "original"));
        assertThrows(ResourceConflictException.class, () -> results.apply(success(p, "changed")));
        assertEquals("original", loaded(p).getTransactionRef());
        released(5);
    }

    @Test
    void sameProviderTransactionOnOtherBookingRollsBackConfirmationAndCanRetryCorrectReference() {
        Long a = order("result-ref-a");
        var first = attempt(a, "p", Payment.PaymentMethod.VNPAY);
        results.apply(success(first, "shared-tx"));
        Long b = create("result-ref-b", 1).booking().id();
        var second = attempt(b, "p", Payment.PaymentMethod.VNPAY);
        assertThrows(org.springframework.dao.DataIntegrityViolationException.class,
                () -> results.apply(success(second, "shared-tx")));
        assertEquals(Booking.BookingStatus.PENDING, state(b));
        assertNull(accepted(b));
        assertNull(loaded(second).getPaidAt());
        assertEquals(Payment.PaymentStatus.PENDING, loaded(second).getPaymentStatus());
        assertEquals(1, events.values.size());
        results.apply(success(second, "distinct-tx"));
        assertEquals(second.getId(), accepted(b));
        assertEquals(2, events.values.size());
        stock().forEach(row -> {
            assertEquals(3, row.getRoomsAvailable());
            assertEquals(2L, row.getVersion());
        });
    }

    @Test
    void failureWritingBookingRollsBackPaymentAndSuppressesAfterCommitEventThenRetryWorks() {
        Long id = order("result-root-rollback");
        var p = attempt(id, "p", Payment.PaymentMethod.VNPAY);
        jdbc.execute(
                "CREATE TRIGGER result_root_failure BEFORE UPDATE ON bookings FOR EACH ROW BEGIN IF NEW.status='CONFIRMED' THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='result fixture failure'; END IF; END");
        try {
            assertThrows(RuntimeException.class, () -> results.apply(success(p, "tx-rollback")));
        } finally {
            jdbc.execute("DROP TRIGGER result_root_failure");
        }
        assertEquals(Booking.BookingStatus.PENDING, state(id));
        assertNull(accepted(id));
        assertNull(loaded(p).getPaidAt());
        assertTrue(events.values.isEmpty());
        heldOnce();
        results.apply(success(p, "tx-rollback"));
        confirmed(id, p);
    }

    @Test
    void expiryInventoryFailureRollsBackPaymentRootAndEveryNightThenRetryWorks() {
        Long id = order("result-expiry-rollback");
        var p = attempt(id, "p", Payment.PaymentMethod.VNPAY);
        clock.time.set(bookings.findById(id).orElseThrow().getExpiresAt());
        jdbc.execute(
                "CREATE TRIGGER result_stock_failure BEFORE UPDATE ON room_availability FOR EACH ROW BEGIN IF NEW.stay_date='"
                        + day.plusDays(1)
                        + "' THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='result stock fixture failure'; END IF; END");
        try {
            assertThrows(RuntimeException.class, () -> results.apply(success(p, "tx-stock")));
        } finally {
            jdbc.execute("DROP TRIGGER result_stock_failure");
        }
        assertEquals(Booking.BookingStatus.PENDING, state(id));
        heldOnce();
        assertNull(loaded(p).getPaidAt());
        assertNull(loaded(p).getRefundRef());
        assertTrue(events.values.isEmpty());
        results.apply(success(p, "tx-stock"));
        released(5);
    }

    @Test
    void concurrentSameSuccessConfirmsExactlyOnce() throws Exception {
        Long id = order("result-same-race");
        var p = attempt(id, "p", Payment.PaymentMethod.VNPAY);
        var decisions = race(2, i -> results.apply(success(p, "same-tx")));
        assertEquals(1, decisions.stream().filter(d -> d == PaymentResultTransactions.Decision.CONFIRMED).count());
        assertEquals(1, decisions.stream().filter(d -> d == PaymentResultTransactions.Decision.REPLAY).count());
        confirmed(id, p);
        assertEquals(1, events.values.size());
    }

    @Test
    void concurrentDifferentAttemptsChooseOneAndQueueOtherWithoutDoubleReservation() throws Exception {
        Long id = order("result-attempt-race");
        var a = attempt(id, "a", Payment.PaymentMethod.VNPAY);
        results.apply(failure(a));
        var b = attempt(id, "b", Payment.PaymentMethod.VNPAY);
        var decisions = race(2, i -> results.apply(success(i == 0 ? a : b, "transaction-" + i)));
        assertEquals(1, decisions.stream().filter(d -> d == PaymentResultTransactions.Decision.CONFIRMED).count());
        assertEquals(1, decisions.stream().filter(d -> d == PaymentResultTransactions.Decision.REFUND_QUEUED).count());
        var all = payments.findAllByBooking_IdOrderByIdAsc(id);
        assertEquals(1, all.stream().filter(p -> p.getPaymentStatus() == Payment.PaymentStatus.SUCCESS).count());
        assertEquals(1, all.stream().filter(p -> p.getPaymentStatus() == Payment.PaymentStatus.REFUND_PENDING).count());
        assertNotNull(accepted(id));
        heldOnce();
        assertEquals(1, events.values.size());
    }

    @Test
    void callbackBlockedByRootLockRechecksDeadlineAfterActualMysqlWait() throws Exception {
        Long id = order("result-wait-deadline");
        var p = attempt(id, "p", Payment.PaymentMethod.VNPAY);
        Instant deadline = bookings.findById(id).orElseThrow().getExpiresAt();
        var held = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var holder = pool.submit(() -> tx.executeWithoutResult(s -> {
                bookings.findLockedById(id).orElseThrow();
                pause(held, release);
            }));
            try {
                assertTrue(held.await(10, TimeUnit.SECONDS));
                var callback = pool.submit(() -> results.apply(success(p, "wait-tx")));
                awaitSqlLockWait();
                clock.time.set(deadline);
                release.countDown();
                holder.get(10, TimeUnit.SECONDS);
                assertEquals(PaymentResultTransactions.Decision.REFUND_QUEUED, callback.get(10, TimeUnit.SECONDS));
            } finally {
                release.countDown();
            }
        }
        assertEquals(Booking.BookingStatus.EXPIRED, state(id));
        released(5);
        assertNull(accepted(id));
    }

    @Test
    void cancelAndCallbackSerializeToEitherConfirmationOrCancellationWithRefund() throws Exception {
        Long id = order("result-cancel-race");
        var p = attempt(id, "p", Payment.PaymentMethod.VNPAY);
        race(2, i -> {
            if (i == 0) {
                return results.apply(success(p, "cancel-race-tx"));
            }
            try {
                return cancel(actor, id, "race");
            } catch (ResourceConflictException expected) {
                return expected;
            }
        });
        assertEquals(Booking.BookingStatus.CANCELLED, state(id));
        released(5);
        assertEquals(Payment.PaymentStatus.REFUND_PENDING, loaded(p).getPaymentStatus());
        if (accepted(id) != null) {
            assertEquals(p.getId(), accepted(id));
            assertEquals(Payment.RefundReason.GUEST_CANCELLATION, loaded(p).getRefundReason());
            assertEquals(1, events.values.size());
        } else {
            assertEquals(Payment.RefundReason.LATE_PAYMENT, loaded(p).getRefundReason());
            assertTrue(events.values.isEmpty());
        }
    }

    @Test
    void failedAtDeadlineCommitsExpiryButNeverClaimsMoneyReceived() {
        Long id = order("result-failed-due");
        var p = attempt(id, "p", Payment.PaymentMethod.VNPAY);
        clock.time.set(bookings.findById(id).orElseThrow().getExpiresAt());
        assertEquals(PaymentResultTransactions.Decision.FAILED, results.apply(failure(p)));
        assertEquals(Booking.BookingStatus.EXPIRED, state(id));
        released(5);
        assertNull(loaded(p).getPaidAt());
        assertNull(loaded(p).getRefundRef());
    }
}
