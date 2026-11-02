package vn.staynest.feature.booking;

import vn.staynest.feature.payment.gateway.RefundGateway;
import vn.staynest.feature.payment.gateway.RefundGatewayRegistry;

import java.util.List;
import java.util.concurrent.*;
import java.util.function.Function;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.*;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.staynest.exception.*;
import vn.staynest.feature.payment.*;
import static org.junit.jupiter.api.Assertions.*;

@AutoConfigureMockMvc
@Import({ BookingControllerIntegrationTest.ClockConfig.class, vn.staynest.support.JdbcTestHooks.class,
        PaymentInitiationMySqlIntegrationTest.GatewayConfig.class, PaymentResultMySqlIntegrationTest.EventConfig.class,
        RefundMySqlIntegrationTest.RefundConfig.class })
@org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named = "STAYNEST_MYSQL_TEST_URL", matches = ".+")
class RefundMySqlIntegrationTest extends ConfirmedCancellationMySqlIntegrationTest {
    static RefundGateway.Result echo(RefundGateway.Request r, RefundGateway.Outcome outcome) {
        return new RefundGateway.Result(outcome, r.refundRef(), r.transactionRef(), r.amount(), r.currency());
    }

    static class TestRefundGateway implements RefundGateway {
        final PaymentRepository payments;
        final List<Request> calls = new CopyOnWriteArrayList<>();
        volatile Function<Request, Result> action = r -> echo(r, Outcome.CONFIRMED);

        TestRefundGateway(PaymentRepository payments) {
            this.payments = payments;
        }

        public Payment.PaymentMethod method() {
            return Payment.PaymentMethod.VNPAY;
        }

        public Result refund(Request request) {
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive(),
                    "Refund I/O must not hold a transaction");
            var committed = payments.findById(request.paymentId()).orElseThrow();
            assertEquals(request.refundRef(), committed.getRefundRef());
            assertEquals(request.amount(), committed.getRefundAmount());
            assertNotEquals(Payment.PaymentStatus.SUCCESS, committed.getPaymentStatus());
            calls.add(request);
            return action.apply(request);
        }

        void reset() {
            calls.clear();
            action = r -> echo(r, Outcome.CONFIRMED);
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class RefundConfig {
        @Bean
        TestRefundGateway testRefundGateway(PaymentRepository payments) {
            return new TestRefundGateway(payments);
        }
    }

    @Autowired
    RefundService refunds;
    @Autowired
    RefundTransactions refundTransactions;
    @Autowired
    TestRefundGateway refundGateway;

    @Override
    @BeforeEach
    void fixture() {
        super.fixture();
        refundGateway.reset();
    }

    Payment cancelled(String key) {
        Long id = order(key);
        var p = paid(id);
        cancel(actor, id, "Refund requested");
        return p;
    }

    @Test
    void confirmedRefundRecordsTimestampAndReplayNeverCallsProviderAgain() {
        var p = cancelled("refund-success");
        String ref = loaded(p).getRefundRef();
        var result = refunds.process(p.getId());
        assertEquals(200, result.httpStatus());
        assertEquals(Payment.PaymentStatus.REFUNDED, result.response().paymentStatus());
        var timestamp = loaded(p).getRefundedAt();
        assertNotNull(timestamp);
        clock.time.set(clock.instant().plusSeconds(100));
        refunds.process(p.getId());
        assertEquals(timestamp, loaded(p).getRefundedAt());
        assertEquals(ref, loaded(p).getRefundRef());
        assertEquals(1, refundGateway.calls.size());
        assertEquals(p.getId(), accepted(p.getBooking().getId()));
        released(5);
    }

    @Test
    void rejectionThenRetryReusesReferenceAndAmountAndCanBecomeRefunded() {
        var p = cancelled("refund-retry");
        refundGateway.action = r -> echo(r, RefundGateway.Outcome.REJECTED);
        assertEquals(Payment.PaymentStatus.REFUND_FAILED, refunds.process(p.getId()).response().paymentStatus());
        assertNull(loaded(p).getRefundedAt());
        refundGateway.action = r -> echo(r, RefundGateway.Outcome.CONFIRMED);
        refunds.process(p.getId());
        assertEquals(refundGateway.calls.get(0), refundGateway.calls.get(1));
        assertEquals(Payment.PaymentStatus.REFUNDED, loaded(p).getPaymentStatus());
        released(5);
    }

    @Test
    void timeoutAndWrongEchoKeepPendingUntilSameRefLookupConfirms() {
        var p = cancelled("refund-timeout");
        refundGateway.action = r -> {
            throw new IllegalStateException("timeout after provider may have refunded");
        };
        assertEquals(202, refunds.process(p.getId()).httpStatus());
        assertEquals(Payment.PaymentStatus.REFUND_PENDING, loaded(p).getPaymentStatus());
        refundGateway.action = r -> new RefundGateway.Result(RefundGateway.Outcome.CONFIRMED, "wrong",
                r.transactionRef(), r.amount(), r.currency());
        assertEquals(202, refunds.process(p.getId()).httpStatus());
        assertNull(loaded(p).getRefundedAt());
        refundGateway.action = r -> echo(r, RefundGateway.Outcome.CONFIRMED);
        refunds.process(p.getId());
        assertEquals(refundGateway.calls.get(0), refundGateway.calls.get(2));
        assertEquals(Payment.PaymentStatus.REFUNDED, loaded(p).getPaymentStatus());
    }

    @Test
    void unavailableCapabilityDoesNotMutateFailedIntentOrInventRefund() {
        var p = cancelled("refund-unavailable");
        refundGateway.action = r -> echo(r, RefundGateway.Outcome.REJECTED);
        refunds.process(p.getId());
        String ref = loaded(p).getRefundRef();
        var empty = new RefundService(refundTransactions, new RefundGatewayRegistry(List.of()));
        assertThrows(PaymentUnavailableException.class, () -> empty.process(p.getId()));
        assertEquals(Payment.PaymentStatus.REFUND_FAILED, loaded(p).getPaymentStatus());
        assertEquals(ref, loaded(p).getRefundRef());
        assertEquals(1, refundGateway.calls.size());
    }

    @Test
    void successOrZeroRefundCannotBeDispatchedAndInvalidIdNeverCallsProvider() {
        Long id = order("refund-invalid-state");
        var p = paid(id);
        assertThrows(ResourceConflictException.class, () -> refunds.process(p.getId()));
        assertTrue(refundGateway.calls.isEmpty());
        assertThrows(InvalidRequestException.class, () -> refunds.process(0L));
        assertThrows(ResourceNotFoundException.class, () -> refunds.process(Long.MAX_VALUE));
        assertTrue(refundGateway.calls.isEmpty());
    }

    @Test
    void twoConcurrentDispatchesMayCallTwiceButUseSameProviderIdentityAndRecordOneCompletion() throws Exception {
        var p = cancelled("refund-concurrent");
        var entered = new CountDownLatch(2);
        refundGateway.action = r -> {
            entered.countDown();
            try {
                assertTrue(entered.await(10, TimeUnit.SECONDS));
            } catch (InterruptedException ex) {
                throw new RuntimeException(ex);
            }
            return echo(r, RefundGateway.Outcome.CONFIRMED);
        };
        race(2, i -> refunds.process(p.getId()));
        assertEquals(2, refundGateway.calls.size());
        assertEquals(refundGateway.calls.get(0), refundGateway.calls.get(1));
        assertEquals(Payment.PaymentStatus.REFUNDED, loaded(p).getPaymentStatus());
        assertNotNull(loaded(p).getRefundedAt());
        released(5);
    }

    @Test
    void lateRejectedOrUnknownResultCannotDowngradeConfirmedRefund() {
        var p = cancelled("refund-result-order");
        var prepared = refundTransactions.prepare(p.getId(), java.util.Set.of(Payment.PaymentMethod.VNPAY));
        var request = prepared.request();
        refundTransactions.record(request, echo(request, RefundGateway.Outcome.CONFIRMED));
        var time = loaded(p).getRefundedAt();
        refundTransactions.record(request, echo(request, RefundGateway.Outcome.REJECTED));
        refundTransactions.record(request, RefundGateway.Result.unknown());
        assertEquals(Payment.PaymentStatus.REFUNDED, loaded(p).getPaymentStatus());
        assertEquals(time, loaded(p).getRefundedAt());
    }

    @Test
    void resultWriteFailureReturnsPending202ThenSameReferenceRetryReconciles() {
        var p = cancelled("refund-result-rollback");
        jdbc.execute(
                "CREATE TRIGGER refund_record_failure BEFORE UPDATE ON payments FOR EACH ROW BEGIN IF NEW.payment_status='REFUNDED' THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='refund record fixture failure'; END IF; END");
        try {
            assertEquals(202, refunds.process(p.getId()).httpStatus());
        } finally {
            jdbc.execute("DROP TRIGGER refund_record_failure");
        }
        assertEquals(Payment.PaymentStatus.REFUND_PENDING, loaded(p).getPaymentStatus());
        assertNull(loaded(p).getRefundedAt());
        refunds.process(p.getId());
        assertEquals(refundGateway.calls.get(0), refundGateway.calls.get(1));
        assertEquals(Payment.PaymentStatus.REFUNDED, loaded(p).getPaymentStatus());
        released(5);
    }

    @Test
    void prepareWriteFailureRollsBackBeforeIoAndKeepsFailedReference() {
        var p = cancelled("refund-prepare-rollback");
        refundGateway.action = r -> echo(r, RefundGateway.Outcome.REJECTED);
        refunds.process(p.getId());
        String ref = loaded(p).getRefundRef();
        jdbc.execute(
                "CREATE TRIGGER refund_prepare_failure BEFORE UPDATE ON payments FOR EACH ROW BEGIN IF NEW.payment_status='REFUND_PENDING' THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='refund prepare fixture failure'; END IF; END");
        try {
            assertThrows(ResourceConflictException.class, () -> refunds.process(p.getId()));
        } finally {
            jdbc.execute("DROP TRIGGER refund_prepare_failure");
        }
        assertEquals(Payment.PaymentStatus.REFUND_FAILED, loaded(p).getPaymentStatus());
        assertEquals(ref, loaded(p).getRefundRef());
        assertEquals(1, refundGateway.calls.size());
    }

    @Test
    void gatewayPauseDoesNotKeepBookingLockedAndHistoryCanReadCommittedIntent() throws Exception {
        var p = cancelled("refund-io-gap");
        Long id = p.getBooking().getId();
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        refundGateway.action = r -> {
            pause(entered, release);
            return echo(r, RefundGateway.Outcome.CONFIRMED);
        };
        try (var pool = Executors.newFixedThreadPool(2)) {
            var processing = pool.submit(() -> refunds.process(p.getId()));
            try {
                assertTrue(entered.await(10, TimeUnit.SECONDS));
                var lock = pool.submit(() -> tx.execute(s -> bookings.findLockedById(id).orElseThrow().getStatus()));
                assertEquals(Booking.BookingStatus.CANCELLED, lock.get(5, TimeUnit.SECONDS));
                assertEquals(Payment.PaymentStatus.REFUND_PENDING,
                        history(actor, id, 0, 10).attempts().content().getFirst().paymentStatus());
                release.countDown();
                processing.get(10, TimeUnit.SECONDS);
            } finally {
                release.countDown();
            }
        }
        released(5);
    }

    @Test
    void lateAndDuplicateRefundsUseSameDispatcherWithoutChangingAcceptedOrInventory() {
        Long id = order("refund-duplicate");
        var first = attempt(id, "first", Payment.PaymentMethod.VNPAY);
        results.apply(failure(first));
        var extra = attempt(id, "extra", Payment.PaymentMethod.VNPAY);
        results.apply(success(first, "first-tx"));
        results.apply(success(extra, "extra-tx"));
        refunds.process(extra.getId());
        assertEquals(Payment.PaymentStatus.REFUNDED, loaded(extra).getPaymentStatus());
        assertEquals(first.getId(), accepted(id));
        confirmed(id, first);
        cancel(actor, id, "Cancel accepted");
        refunds.process(first.getId());
        assertEquals(Payment.PaymentStatus.REFUNDED, loaded(first).getPaymentStatus());
        assertEquals(first.getId(), accepted(id));
        released(5);
    }

    @Test
    void persistedIntentChangeDuringIoCannotAttachResultToAnotherRefund() {
        var p = cancelled("refund-identity-change");
        var prepared = refundTransactions.prepare(p.getId(), java.util.Set.of(Payment.PaymentMethod.VNPAY));
        var request = prepared.request();
        jdbc.update("UPDATE payments SET refund_ref=? WHERE id=?", "fixture-different-ref", p.getId());
        assertThrows(ResourceConflictException.class,
                () -> refundTransactions.record(request, echo(request, RefundGateway.Outcome.CONFIRMED)));
        assertEquals(Payment.PaymentStatus.REFUND_PENDING, loaded(p).getPaymentStatus());
        assertNull(loaded(p).getRefundedAt());
    }

    @Test
    void lateMoneyRefundCanCompleteWithoutAcceptedPointerOrRestoringExpiredBooking() {
        Long id = order("refund-late");
        var p = attempt(id, "late", Payment.PaymentMethod.VNPAY);
        clock.time.set(bookings.findById(id).orElseThrow().getExpiresAt());
        results.apply(success(p, "late-tx"));
        refunds.process(p.getId());
        assertEquals(Booking.BookingStatus.EXPIRED, state(id));
        assertNull(accepted(id));
        assertEquals(Payment.PaymentStatus.REFUNDED, loaded(p).getPaymentStatus());
        assertEquals(p.getAmount(), loaded(p).getRefundAmount());
        released(5);
    }
}
