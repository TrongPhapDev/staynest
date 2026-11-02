package vn.staynest.feature.booking;

import java.util.List;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import vn.staynest.feature.payment.Payment;
import vn.staynest.feature.user.User;
import vn.staynest.feature.partner.Partner;
import vn.staynest.feature.property.Property;
import vn.staynest.feature.rateplan.RatePlan;
import vn.staynest.exception.ResourceConflictException;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@AutoConfigureMockMvc
@Import({ BookingControllerIntegrationTest.ClockConfig.class, vn.staynest.support.JdbcTestHooks.class,
        PaymentInitiationMySqlIntegrationTest.GatewayConfig.class, PaymentResultMySqlIntegrationTest.EventConfig.class,
        RefundMySqlIntegrationTest.RefundConfig.class })
@org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named = "STAYNEST_MYSQL_TEST_URL", matches = ".+")
class BookingNoShowMySqlIntegrationTest extends BookingCompleteMySqlIntegrationTest {
    org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder noShow(User user, Long id) {
        return post("/api/v1/bookings/" + id + "/no-show")
                .with(authentication(UsernamePasswordAuthenticationToken.authenticated(user.getEmail(), "test",
                        List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole())))));
    }

    @Test
    void ownerMarksNoShowAtArrivalWithoutReleasingStockOrRefundingPayment() throws Exception {
        Long id = ready("noshow-exact");
        Long paymentId = accepted(id);
        var before = payments.findById(paymentId).orElseThrow();
        mvc.perform(noShow(owner(), id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("NO_SHOW"))
                .andExpect(jsonPath("$.data.contactEmail").doesNotExist())
                .andExpect(jsonPath("$.data.confirmedPaymentId").doesNotExist());
        assertEquals(Booking.BookingStatus.NO_SHOW, state(id));
        assertEquals(paymentId, accepted(id));
        var after = payments.findById(paymentId).orElseThrow();
        assertEquals(Payment.PaymentStatus.SUCCESS, after.getPaymentStatus());
        assertEquals(before.getPaidAt(), after.getPaidAt());
        assertEquals(java.math.BigDecimal.ZERO, after.getRefundAmount());
        assertNull(after.getRefundRef());
        heldOnce();
        assertEquals(Booking.BookingStatus.NO_SHOW, history(actor, id, 0, 10).bookingStatus());
        assertTrue(gateway.calls.isEmpty());
        assertTrue(refundGateway.calls.isEmpty());
    }

    @Test
    void adminCannotMarkBeforeArrivalButConfirmedCanBeMarkedAfterCheckout() throws Exception {
        Long id = ready("noshow-window");
        var root = bookings.findById(id).orElseThrow();
        clock.time.set(root.getCheckInAt().minusNanos(1000));
        mvc.perform(noShow(admin(), id)).andExpect(status().isConflict());
        assertEquals(Booking.BookingStatus.CONFIRMED, state(id));
        clock.time.set(root.getCheckOutAt().plusSeconds(1));
        mvc.perform(noShow(admin(), id)).andExpect(status().isOk());
        heldOnce();
    }

    @Test
    void noShowReplayDoesNotUpdateAgainAndStillChecksCurrentPermission() throws Exception {
        Long id = ready("noshow-replay");
        var first = as(owner(), () -> stays.noShow(id));
        var updated = bookings.findById(id).orElseThrow().getUpdatedAt();
        clock.time.set(first.checkInAt().minusSeconds(1));
        assertEquals(first, as(owner(), () -> stays.noShow(id)));
        assertEquals(updated, bookings.findById(id).orElseThrow().getUpdatedAt());
        tx.executeWithoutResult(
                s -> em.find(Partner.class, property.getPartner().getId()).setStatus(Partner.PartnerStatus.SUSPENDED));
        mvc.perform(noShow(owner(), id)).andExpect(status().isNotFound());
        mvc.perform(noShow(admin(), id)).andExpect(status().isOk());
        heldOnce();
    }

    @Test
    void bookerAndOtherPartnerCannotMarkNoShowEvenIfClaimLooksOperational() throws Exception {
        Long id = ready("noshow-scope");
        mvc.perform(noShow(actor, id)).andExpect(status().isForbidden());
        var wrong = namedUser("wrong-noshow@example.com", User.UserRole.PARTNER);
        mvc.perform(noShow(wrong, id)).andExpect(status().isNotFound());
        tx.executeWithoutResult(s -> em.find(User.class, actor.getId()).setRole(User.UserRole.PARTNER));
        mvc.perform(post("/api/v1/bookings/" + id + "/no-show").with(authentication(UsernamePasswordAuthenticationToken
                .authenticated(actor.getEmail(), "test", List.of(new SimpleGrantedAuthority("ROLE_PARTNER"))))))
                .andExpect(status().isNotFound());
        assertEquals(Booking.BookingStatus.CONFIRMED, state(id));
        heldOnce();
    }

    @Test
    void lockedStaleAndSuspendedActorsAreBlockedWhileAdminServesHiddenBooking() throws Exception {
        Long id = ready("noshow-actors");
        var owner = owner();
        tx.executeWithoutResult(s -> em.find(User.class, owner.getId()).setStatus(User.UserStatus.LOCKED));
        mvc.perform(noShow(owner, id)).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/bookings/" + id + "/no-show").with(authentication(UsernamePasswordAuthenticationToken
                .authenticated(actor.getEmail(), "test", List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))))))
                .andExpect(status().isForbidden());
        tx.executeWithoutResult(s -> {
            em.find(User.class, owner.getId()).setStatus(User.UserStatus.ACTIVE);
            em.find(Partner.class, property.getPartner().getId()).setStatus(Partner.PartnerStatus.SUSPENDED);
            em.find(Property.class, property.getId()).setStatus(Property.PropertyStatus.INACTIVE);
        });
        mvc.perform(noShow(owner, id)).andExpect(status().isNotFound());
        mvc.perform(noShow(admin(), id)).andExpect(status().isOk());
        heldOnce();
    }

    @Test
    void nonConfirmedStatesAndMissingOrInvalidIdsDoNotChangeAnything() throws Exception {
        Long id = order("noshow-state");
        clock.time.set(bookings.findById(id).orElseThrow().getCheckInAt());
        for (String state : List.of("PENDING", "CHECKED_IN", "COMPLETED", "CANCELLED", "EXPIRED")) {
            jdbc.update("UPDATE bookings SET status=? WHERE id=?", state, id);
            mvc.perform(noShow(admin(), id)).andExpect(status().isConflict());
            assertEquals(state, state(id).name());
        }
        mvc.perform(noShow(admin(), 0L)).andExpect(status().isBadRequest());
        mvc.perform(noShow(admin(), Long.MAX_VALUE)).andExpect(status().isNotFound());
        heldOnce();
    }

    @Test
    void freeConfirmedBookingCanBeNoShowWithoutCreatingPayment() throws Exception {
        tx.executeWithoutResult(
                s -> em.find(RatePlan.class, rate.getId()).setPriceModifierPercent(new java.math.BigDecimal("-100")));
        Long id = order("noshow-free");
        clock.time.set(bookings.findById(id).orElseThrow().getCheckInAt());
        mvc.perform(noShow(owner(), id)).andExpect(status().isOk());
        assertEquals(0, payments.count());
        assertNull(accepted(id));
        heldOnce();
    }

    @Test
    void twoOperatorsNoShowSameBookingReturnSameTerminalResult() throws Exception {
        Long id = ready("noshow-two-operators");
        var owner = owner();
        var admin = admin();
        var values = race(2, i -> as(i == 0 ? owner : admin, () -> stays.noShow(id)));
        assertEquals(values.get(0), values.get(1));
        assertEquals(Booking.BookingStatus.NO_SHOW, state(id));
        heldOnce();
    }

    @Test
    void checkInVersusNoShowAcceptsOneDecisionAndRejectsTheOther() throws Exception {
        Long id = ready("noshow-vs-checkin");
        var owner = owner();
        var admin = admin();
        var codes = race(2, i -> {
            try {
                as(i == 0 ? owner : admin, () -> i == 0 ? stays.checkIn(id) : stays.noShow(id));
                return 200;
            } catch (ResourceConflictException expected) {
                return 409;
            }
        });
        assertEquals(1, codes.stream().filter(code -> code == 200).count());
        assertEquals(1, codes.stream().filter(code -> code == 409).count());
        assertTrue(List.of(Booking.BookingStatus.CHECKED_IN, Booking.BookingStatus.NO_SHOW).contains(state(id)));
        heldOnce();
    }

    @Test
    void cancelledBeforeArrivalCannotBeResurrectedAsNoShow() throws Exception {
        Long id = ready("noshow-cancel-first");
        var start = bookings.findById(id).orElseThrow().getCheckInAt();
        clock.time.set(start.minusSeconds(1));
        cancel(actor, id, "Changed plans");
        clock.time.set(start);
        mvc.perform(noShow(admin(), id)).andExpect(status().isConflict());
        assertEquals(Booking.BookingStatus.CANCELLED, state(id));
        released(5);
    }

    @Test
    void noShowCannotBeCancelledCheckedInOrCompletedAfterwards() throws Exception {
        Long id = ready("noshow-terminal");
        as(owner(), () -> stays.noShow(id));
        mvc.perform(cancelAs(actor, id, "Too late")).andExpect(status().isConflict());
        mvc.perform(checkIn(owner(), id)).andExpect(status().isConflict());
        clock.time.set(bookings.findById(id).orElseThrow().getCheckOutAt());
        mvc.perform(complete(admin(), id)).andExpect(status().isConflict());
        heldOnce();
        assertEquals(Payment.PaymentStatus.SUCCESS, payments.findById(accepted(id)).orElseThrow().getPaymentStatus());
    }

    @Test
    void rootWaitAcrossArrivalUsesClockAfterLockAndThenMarksNoShow() throws Exception {
        Long id = ready("noshow-root-wait");
        var start = bookings.findById(id).orElseThrow().getCheckInAt();
        clock.time.set(start.minusSeconds(1));
        var admin = admin();
        var held = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var holder = pool.submit(() -> tx.executeWithoutResult(s -> {
                bookings.findLockedById(id).orElseThrow();
                pause(held, release);
            }));
            try {
                assertTrue(held.await(10, TimeUnit.SECONDS));
                var calling = pool.submit(() -> as(admin, () -> stays.noShow(id)));
                awaitSqlLockWait();
                clock.time.set(start);
                release.countDown();
                holder.get(10, TimeUnit.SECONDS);
                assertEquals("NO_SHOW", calling.get(10, TimeUnit.SECONDS).status());
            } finally {
                release.countDown();
            }
        }
        heldOnce();
    }

    @Test
    void noShowUpdateFailureRollsBackAndRetryKeepsMoneyAndStockUnchanged() throws Exception {
        Long id = ready("noshow-rollback");
        jdbc.execute(
                "CREATE TRIGGER noshow_fixture_failure BEFORE UPDATE ON bookings FOR EACH ROW BEGIN IF NEW.status='NO_SHOW' THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='noshow fixture failure'; END IF; END");
        try {
            mvc.perform(noShow(owner(), id)).andExpect(status().isConflict());
        } finally {
            jdbc.execute("DROP TRIGGER noshow_fixture_failure");
        }
        assertEquals(Booking.BookingStatus.CONFIRMED, state(id));
        heldOnce();
        mvc.perform(noShow(owner(), id)).andExpect(status().isOk());
        heldOnce();
    }
}
