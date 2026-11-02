package vn.staynest.feature.booking;

import vn.staynest.feature.payment.gateway.RefundGateway;
import vn.staynest.feature.payment.gateway.RefundGatewayRegistry;

import java.util.List;
import java.util.Set;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import vn.staynest.feature.payment.*;
import static org.junit.jupiter.api.Assertions.*;

@AutoConfigureMockMvc
@Import({ BookingControllerIntegrationTest.ClockConfig.class, vn.staynest.support.JdbcTestHooks.class,
        PaymentInitiationMySqlIntegrationTest.GatewayConfig.class, PaymentResultMySqlIntegrationTest.EventConfig.class,
        RefundMySqlIntegrationTest.RefundConfig.class })
@org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named = "STAYNEST_MYSQL_TEST_URL", matches = ".+")
class RefundDispatchMySqlIntegrationTest extends RefundAdminMySqlIntegrationTest {
    @Autowired
    RefundDispatchWorker dispatcher;
    final Set<Payment.PaymentMethod> supported = Set.of(Payment.PaymentMethod.VNPAY);

    @Test
    void newPendingIntentIsDispatchedWithoutActorAndFailedIsNotAutomaticallyRetried() {
        var p = cancelled("dispatch-new");
        refundGateway.action = r -> echo(r, RefundGateway.Outcome.REJECTED);
        var result = dispatcher.runBatch(20);
        assertEquals(1, result.dispatched());
        assertEquals(1, result.rejected());
        assertEquals(Payment.PaymentStatus.REFUND_FAILED, loaded(p).getPaymentStatus());
        assertEquals(0, dispatcher.runBatch(20).scanned());
        assertEquals(1, refundGateway.calls.size());
        released(5);
    }

    @Test
    void unknownPersistsBackoffAndEqualityDispatchesSameReferenceAfterRestartLikeNewWorker() {
        var p = cancelled("dispatch-unknown");
        refundGateway.action = r -> RefundGateway.Result.unknown();
        var first = dispatcher.runBatch(20);
        assertEquals(1, first.pending());
        var stored = loaded(p);
        assertEquals(1, stored.getRefundDispatchAttempts());
        assertEquals(clock.instant().truncatedTo(java.time.temporal.ChronoUnit.MICROS).plusSeconds(60),
                stored.getRefundNextAttemptAt());
        assertNull(stored.getRefundedAt());
        clock.time.set(stored.getRefundNextAttemptAt().minusNanos(1000));
        assertEquals(0, dispatcher.runBatch(20).scanned());
        clock.time.set(stored.getRefundNextAttemptAt());
        refundGateway.action = r -> echo(r, RefundGateway.Outcome.CONFIRMED);
        var recreated = new RefundDispatchWorker(refundTransactions, refunds,
                new RefundGatewayRegistry(List.of(refundGateway)));
        assertEquals(1, recreated.runBatch(20).refunded());
        assertEquals(refundGateway.calls.get(0), refundGateway.calls.get(1));
        assertEquals(2, loaded(p).getRefundDispatchAttempts());
        assertNull(loaded(p).getRefundNextAttemptAt());
        released(5);
    }

    @Test
    void consecutiveUnknownUsesExponentialBackoffAndNeverInventsRefundedTimestamp() {
        var p = cancelled("dispatch-exponential");
        refundGateway.action = r -> RefundGateway.Result.unknown();
        dispatcher.runBatch(20);
        clock.time.set(loaded(p).getRefundNextAttemptAt());
        var second = clock.instant();
        dispatcher.runBatch(20);
        assertEquals(second.plusSeconds(120), loaded(p).getRefundNextAttemptAt());
        assertEquals(2, loaded(p).getRefundDispatchAttempts());
        assertNull(loaded(p).getRefundedAt());
    }

    @Test
    void twoOverlappingWorkersDoNotDispatchAgainDuringPersistedBackoffWindow() throws Exception {
        var p = cancelled("dispatch-workers");
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        refundGateway.action = r -> {
            pause(entered, release);
            return echo(r, RefundGateway.Outcome.CONFIRMED);
        };
        try (var pool = Executors.newSingleThreadExecutor()) {
            var first = pool.submit(() -> dispatcher.runBatch(20));
            try {
                assertTrue(entered.await(10, TimeUnit.SECONDS));
                assertEquals(0, dispatcher.runBatch(20).dispatched());
                assertNull(refundTransactions.prepareDue(p.getId(), supported));
                release.countDown();
                assertEquals(1, first.get(10, TimeUnit.SECONDS).refunded());
            } finally {
                release.countDown();
            }
        }
        assertEquals(1, refundGateway.calls.size());
        released(5);
    }

    @Test
    void candidateSelectionFiltersMethodStateAndFutureTimeAndHonorsBatchLimit() {
        var p = cancelled("dispatch-filter");
        assertEquals(List.of(p.getId()), refundTransactions.candidates(supported, 1));
        assertTrue(refundTransactions.candidates(Set.of(Payment.PaymentMethod.MOMO), 20).isEmpty());
        refundGateway.action = r -> RefundGateway.Result.unknown();
        dispatcher.runBatch(1);
        assertTrue(refundTransactions.candidates(supported, 1).isEmpty());
        assertEquals(0, dispatcher.runBatch(1).scanned());
    }

    @Test
    void noCapabilitySkipsWithoutChangingDispatchState() {
        var p = cancelled("dispatch-no-adapter");
        var empty = new RefundDispatchWorker(refundTransactions, refunds, new RefundGatewayRegistry(List.of()));
        assertEquals(0, empty.runBatch(20).scanned());
        assertEquals(0, loaded(p).getRefundDispatchAttempts());
        assertNull(loaded(p).getRefundNextAttemptAt());
        assertTrue(refundGateway.calls.isEmpty());
    }

    @Test
    void brokenIntentIsDeferredAndOtherCandidateStillCompletes() {
        var broken = cancelled("dispatch-broken");
        Long secondId = create("dispatch-healthy", 1).booking().id();
        var healthy = paid(secondId);
        cancel(actor, secondId, "Refund");
        jdbc.update("UPDATE payments SET refund_ref=NULL WHERE id=?", broken.getId());
        var result = dispatcher.runBatch(20);
        assertEquals(1, result.errors());
        assertEquals(1, result.refunded());
        assertEquals(Payment.PaymentStatus.REFUND_PENDING, loaded(broken).getPaymentStatus());
        assertNotNull(loaded(broken).getRefundNextAttemptAt());
        assertEquals(Payment.PaymentStatus.REFUNDED, loaded(healthy).getPaymentStatus());
    }

    @Test
    void resultDbFailureKeepsCommittedBackoffThenReconcilesUsingSameRef() {
        var p = cancelled("dispatch-record-failure");
        jdbc.execute(
                "CREATE TRIGGER dispatch_record_failure BEFORE UPDATE ON payments FOR EACH ROW BEGIN IF NEW.payment_status='REFUNDED' THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='dispatch fixture failure'; END IF; END");
        try {
            assertEquals(1, dispatcher.runBatch(20).pending());
        } finally {
            jdbc.execute("DROP TRIGGER dispatch_record_failure");
        }
        assertEquals(1, loaded(p).getRefundDispatchAttempts());
        assertNull(loaded(p).getRefundedAt());
        assertEquals(0, dispatcher.runBatch(20).scanned());
        clock.time.set(loaded(p).getRefundNextAttemptAt());
        assertEquals(1, dispatcher.runBatch(20).refunded());
        assertEquals(refundGateway.calls.get(0), refundGateway.calls.get(1));
    }

    @Test
    void prepareClaimDbFailureDoesNotCallGatewayOrPersistCounter() {
        var p = cancelled("dispatch-claim-rollback");
        jdbc.execute(
                "CREATE TRIGGER dispatch_claim_failure BEFORE UPDATE ON payments FOR EACH ROW BEGIN IF NEW.refund_dispatch_attempts>OLD.refund_dispatch_attempts THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='dispatch claim fixture failure'; END IF; END");
        try {
            assertEquals(1, dispatcher.runBatch(20).errors());
        } finally {
            jdbc.execute("DROP TRIGGER dispatch_claim_failure");
        }
        assertEquals(0, loaded(p).getRefundDispatchAttempts());
        assertNull(loaded(p).getRefundNextAttemptAt());
        assertTrue(refundGateway.calls.isEmpty());
        assertEquals(1, dispatcher.runBatch(20).refunded());
    }

    @Test
    void dueCheckRefreshesStateAndClockAfterMysqlRootLockWait() throws Exception {
        var p = cancelled("dispatch-root-wait");
        var held = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var holder = pool.submit(() -> tx.executeWithoutResult(s -> {
                bookings.findLockedById(p.getBooking().getId()).orElseThrow();
                jdbc.update("UPDATE payments SET refund_next_attempt_at=? WHERE id=?",
                        java.sql.Timestamp.from(clock.instant().plusSeconds(600)), p.getId());
                pause(held, release);
            }));
            try {
                assertTrue(held.await(10, TimeUnit.SECONDS));
                var claiming = pool.submit(() -> refundTransactions.prepareDue(p.getId(), supported));
                awaitSqlLockWait();
                release.countDown();
                holder.get(10, TimeUnit.SECONDS);
                assertNull(claiming.get(10, TimeUnit.SECONDS));
            } finally {
                release.countDown();
            }
        }
        assertEquals(0, loaded(p).getRefundDispatchAttempts());
        assertTrue(refundGateway.calls.isEmpty());
    }

    @Test
    void schemaHasDispatchDefaultsIndexAndCounterCheckOnActualMysql() {
        assertEquals("0", jdbc.queryForObject(
                "SELECT COLUMN_DEFAULT FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='payments' AND COLUMN_NAME='refund_dispatch_attempts'",
                String.class));
        assertEquals(3, jdbc.queryForObject(
                "SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='payments' AND INDEX_NAME='idx_payments_refund_due'",
                Integer.class));
        var p = cancelled("dispatch-schema");
        assertSqlCode(3819, () -> jdbc.update("UPDATE payments SET refund_dispatch_attempts=-1 WHERE id=?", p.getId()));
        assertEquals(0, loaded(p).getRefundDispatchAttempts());
    }

    @Test
    void batchLimitOneDoesNotDrainTwoDueRefundsInOneTick() {
        cancelled("dispatch-limit-first");
        Long id = create("dispatch-limit-second", 1).booking().id();
        var second = paid(id);
        cancel(actor, id, "Refund");
        var firstBatch = dispatcher.runBatch(1);
        assertEquals(1, firstBatch.scanned());
        assertEquals(1, firstBatch.refunded());
        assertEquals(1, refundGateway.calls.size());
        assertEquals(1, payments.findAll().stream()
                .filter(p -> p.getPaymentStatus() == Payment.PaymentStatus.REFUND_PENDING).count());
        assertEquals(1, dispatcher.runBatch(1).refunded());
        assertEquals(2, refundGateway.calls.size());
    }
}
