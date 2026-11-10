package vn.staynest.feature.booking;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import vn.staynest.exception.*;
import vn.staynest.feature.payment.*;
import vn.staynest.feature.user.User;
import vn.staynest.feature.rateplan.RatePlan;
import vn.staynest.feature.cancellationpolicy.CancellationPolicy;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@AutoConfigureMockMvc
@Import({ BookingControllerIntegrationTest.ClockConfig.class, vn.staynest.support.JdbcTestHooks.class,
        PaymentInitiationMySqlIntegrationTest.GatewayConfig.class,
        PaymentResultMySqlIntegrationTest.EventConfig.class })
@org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named = "STAYNEST_MYSQL_TEST_URL", matches = ".+")
class ConfirmedCancellationMySqlIntegrationTest extends PaymentResultMySqlIntegrationTest {
    Payment paid(Long id) {
        var p = attempt(id, "paid", Payment.PaymentMethod.VNPAY);
        results.apply(success(p, "tx-" + p.getId()));
        return p;
    }

    void refund(Payment p, String amount) {
        assertEquals(new BigDecimal(amount), loaded(p).getRefundAmount());
        assertEquals(Payment.PaymentStatus.REFUND_PENDING, loaded(p).getPaymentStatus());
        assertEquals(Payment.RefundReason.GUEST_CANCELLATION, loaded(p).getRefundReason());
        assertNotNull(loaded(p).getRefundRef());
        assertNull(loaded(p).getRefundedAt());
    }

    @Test
    void apiCancelsConfirmedAndKeepsAcceptedPointerWithPendingRefund() throws Exception {
        Long id = order("confirmed-api");
        var p = paid(id);
        clock.time.set(snapshots.findByBooking_Id(id).orElseThrow().getFreeCancelDeadlineAt().minusSeconds(1));
        mvc.perform(cancelAs(actor, id, "Changed plan")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.booking.status").value("CANCELLED"))
                .andExpect(jsonPath("$.data.paymentStatus").value("REFUND_PENDING"))
                .andExpect(jsonPath("$.data.refundAmount").value(1500000));
        released(5);
        refund(p, "1500000");
        assertEquals(p.getId(), accepted(id));
        assertEquals(p.getId(), history(actor, id, 0, 10).acceptedPaymentId());
        assertTrue(gateway.calls.isEmpty());
    }

    @Test
    void equalityAtFreeDeadlineUsesSnapshotPenaltyAndLivePolicyEditsDoNotChangeIt() {
        Long id = order("snapshot-refund");
        var p = paid(id);
        var snapshot = snapshots.findByBooking_Id(id).orElseThrow();
        tx.executeWithoutResult(s -> {
            var policy = em.find(CancellationPolicy.class, this.policy.getId());
            policy.setPenaltyPercent(new BigDecimal("99"));
            policy.setFreeCancelBeforeHours(100);
            em.find(RatePlan.class, rate.getId()).setRefundable(false);
        });
        clock.time.set(snapshot.getFreeCancelDeadlineAt());
        cancel(actor, id, "At deadline");
        refund(p, "1192500");
        released(5);
    }

    @Test
    void nonRefundableCancelsAndReleasesButKeepsPaymentSuccess() {
        tx.executeWithoutResult(s -> em.find(RatePlan.class, rate.getId()).setRefundable(false));
        Long id = order("nonrefund");
        var p = paid(id);
        var response = cancel(actor, id, "Changed");
        assertEquals(BigDecimal.ZERO, response.refundAmount());
        assertEquals("SUCCESS", response.paymentStatus());
        assertNull(loaded(p).getRefundRef());
        assertEquals(p.getId(), accepted(id));
        released(5);
    }

    @Test
    void zeroPriceConfirmedCanCancelWithoutPaymentOrGateway() {
        tx.executeWithoutResult(
                s -> em.find(RatePlan.class, rate.getId()).setPriceModifierPercent(new BigDecimal("-100")));
        Long id = order("free-cancel");
        assertEquals(Booking.BookingStatus.CONFIRMED, state(id));
        var response = cancel(actor, id, "Free order");
        assertNull(response.paymentStatus());
        assertEquals(BigDecimal.ZERO, response.refundAmount());
        assertNull(accepted(id));
        assertEquals(0, payments.count());
        released(5);
    }

    @Test
    void replayAfterClockAndPolicyChangesDoesNotRecalculateOrReplaceReasonTimeAndReference() {
        Long id = order("confirmed-replay");
        var p = paid(id);
        clock.time.set(snapshots.findByBooking_Id(id).orElseThrow().getFreeCancelDeadlineAt());
        var first = cancel(actor, id, "First reason");
        String ref = loaded(p).getRefundRef();
        clock.time.set(bookings.findById(id).orElseThrow().getCheckInAt().plusSeconds(100));
        var replay = cancel(actor, id, "Second reason");
        assertEquals(first.cancelledAt(), replay.cancelledAt());
        assertEquals("First reason", replay.cancelReason());
        assertEquals(first.refundAmount(), replay.refundAmount());
        assertEquals(ref, loaded(p).getRefundRef());
        released(5);
    }

    @Test
    void exactCheckInAndAdminCannotBypassDeadline() throws Exception {
        Long id = order("checkin-limit");
        var p = paid(id);
        clock.time.set(bookings.findById(id).orElseThrow().getCheckInAt());
        for (var user : java.util.List.of(actor, admin())) {
            mvc.perform(cancelAs(user, id, "Late")).andExpect(status().isConflict());
        }
        confirmed(id, p);
        assertNull(loaded(p).getRefundRef());
    }

    @Test
    void ownerAndLockedActorRulesStillApplyToConfirmed() throws Exception {
        Long id = order("confirmed-owner");
        var p = paid(id);
        mvc.perform(cancelAs(owner(), id, "Not my booking")).andExpect(status().isForbidden());
        tx.executeWithoutResult(s -> em.find(User.class, actor.getId()).setStatus(User.UserStatus.LOCKED));
        mvc.perform(cancelAs(actor, id, "Locked")).andExpect(status().isForbidden());
        confirmed(id, p);
        assertEquals("CANCELLED", cancel(admin(), id, "Admin support").booking().status());
        released(5);
    }

    @Test
    void paidConfirmedWithoutAcceptedOrBadPaymentFailsClosedWithoutRelease() throws Exception {
        Long id = order("missing-accepted");
        var p = paid(id);
        jdbc.update("UPDATE bookings SET confirmed_payment_id=NULL WHERE id=?", id);
        mvc.perform(cancelAs(actor, id, "Corrupt")).andExpect(status().isConflict());
        heldOnce();
        assertEquals(Booking.BookingStatus.CONFIRMED, state(id));
        jdbc.update("UPDATE bookings SET confirmed_payment_id=? WHERE id=?", p.getId(), id);
        jdbc.update("UPDATE payments SET payment_status='FAILED' WHERE id=?", p.getId());
        mvc.perform(cancelAs(actor, id, "Corrupt payment")).andExpect(status().isConflict());
        heldOnce();
    }

    @Test
    void concurrentCancelsCreateOneIntentAndReleaseOnlyOnce() throws Exception {
        Long id = order("confirmed-cancel-race");
        var p = paid(id);
        var responses = race(2, i -> cancel(actor, id, "reason-" + i));
        assertEquals(responses.get(0).cancelReason(), responses.get(1).cancelReason());
        assertEquals(responses.get(0).cancelledAt(), responses.get(1).cancelledAt());
        assertNotNull(loaded(p).getRefundRef());
        assertEquals(Booking.BookingStatus.CANCELLED, state(id));
        released(5);
        assertEquals(1, payments.count());
    }

    @Test
    void acceptedCallbackReplayRacingCancelNeverRestoresSuccessOrBooking() throws Exception {
        Long id = order("accepted-replay-cancel");
        var p = paid(id);
        race(2, i -> i == 0 ? results.apply(success(p, "tx-" + p.getId())) : cancel(actor, id, "Cancel"));
        assertEquals(Booking.BookingStatus.CANCELLED, state(id));
        assertEquals(Payment.PaymentStatus.REFUND_PENDING, loaded(p).getPaymentStatus());
        assertEquals(p.getId(), accepted(id));
        released(5);
        assertEquals(1, events.values.size());
    }

    @Test
    void paymentUpdateFailureRollsBackCancellationEveryNightAndReferenceThenRetryWorks() {
        Long id = order("cancel-payment-rollback");
        var p = paid(id);
        jdbc.execute(
                "CREATE TRIGGER cancel_refund_failure BEFORE UPDATE ON payments FOR EACH ROW BEGIN IF NEW.payment_status='REFUND_PENDING' THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='refund fixture failure'; END IF; END");
        try {
            assertThrows(ResourceConflictException.class, () -> cancel(actor, id, "Try"));
        } finally {
            jdbc.execute("DROP TRIGGER cancel_refund_failure");
        }
        confirmed(id, p);
        assertNull(bookings.findById(id).orElseThrow().getCancelledAt());
        assertNull(loaded(p).getRefundRef());
        cancel(actor, id, "Retry");
        released(5);
    }

    @Test
    void inventoryFailureRollsBackConfirmedCancellationAndRefundThenRetryWorks() {
        Long id = order("cancel-stock-rollback");
        var p = paid(id);
        jdbc.execute(
                "CREATE TRIGGER cancel_stock_failure BEFORE UPDATE ON room_availability FOR EACH ROW BEGIN IF NEW.stay_date='"
                        + day.plusDays(1)
                        + "' THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='cancel stock fixture failure'; END IF; END");
        try {
            assertThrows(ResourceConflictException.class, () -> cancel(actor, id, "Try"));
        } finally {
            jdbc.execute("DROP TRIGGER cancel_stock_failure");
        }
        confirmed(id, p);
        assertNull(loaded(p).getRefundRef());
        cancel(actor, id, "Retry");
        released(5);
    }

    @Test
    void inventoryLockWaitAcrossCheckInRejectsWithoutPartialChanges() throws Exception {
        Long id = order("cancel-checkin-wait");
        var p = paid(id);
        Instant checkIn = bookings.findById(id).orElseThrow().getCheckInAt();
        clock.time.set(checkIn.minusSeconds(1));
        var held = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var holder = pool.submit(() -> tx.executeWithoutResult(s -> {
                inventory.findLockedByRoomType_IdAndStayDate(room.getId(), day).orElseThrow();
                pause(held, release);
            }));
            try {
                assertTrue(held.await(10, TimeUnit.SECONDS));
                var cancelling = pool
                        .submit(() -> assertThrows(ResourceConflictException.class, () -> cancel(actor, id, "Wait")));
                awaitSqlLockWait();
                clock.time.set(checkIn);
                release.countDown();
                holder.get(10, TimeUnit.SECONDS);
                cancelling.get(10, TimeUnit.SECONDS);
            } finally {
                release.countDown();
            }
        }
        confirmed(id, p);
        assertNull(loaded(p).getRefundRef());
    }

    @Test
    void crossingFreeDeadlineWhileWaitingForStockUsesActualCancellationTime() throws Exception {
        Long id = order("cancel-free-wait");
        var p = paid(id);
        Instant deadline = snapshots.findByBooking_Id(id).orElseThrow().getFreeCancelDeadlineAt();
        clock.time.set(deadline.minusSeconds(1));
        var held = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var holder = pool.submit(() -> tx.executeWithoutResult(s -> {
                inventory.findLockedByRoomType_IdAndStayDate(room.getId(), day).orElseThrow();
                pause(held, release);
            }));
            try {
                assertTrue(held.await(10, TimeUnit.SECONDS));
                var cancelling = pool.submit(() -> cancel(actor, id, "Wait"));
                awaitSqlLockWait();
                clock.time.set(deadline);
                release.countDown();
                holder.get(10, TimeUnit.SECONDS);
                assertEquals(new BigDecimal("1192500"), cancelling.get(10, TimeUnit.SECONDS).refundAmount());
            } finally {
                release.countDown();
            }
        }
        refund(p, "1192500");
        released(5);
    }
}
