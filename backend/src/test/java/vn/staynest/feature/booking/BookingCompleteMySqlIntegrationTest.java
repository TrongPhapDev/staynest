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
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@AutoConfigureMockMvc
@Import({ BookingControllerIntegrationTest.ClockConfig.class, vn.staynest.support.JdbcTestHooks.class,
        PaymentInitiationMySqlIntegrationTest.GatewayConfig.class, PaymentResultMySqlIntegrationTest.EventConfig.class,
        RefundMySqlIntegrationTest.RefundConfig.class })
@org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named = "STAYNEST_MYSQL_TEST_URL", matches = ".+")
class BookingCompleteMySqlIntegrationTest extends BookingCheckInMySqlIntegrationTest {
    Long checkedIn(String key) {
        Long id = ready(key);
        as(owner(), () -> stays.checkIn(id));
        return id;
    }

    org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder complete(User user, Long id) {
        return post("/api/v1/bookings/" + id + "/complete")
                .with(authentication(UsernamePasswordAuthenticationToken.authenticated(user.getEmail(), "test",
                        List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole())))));
    }

    @Test
    void completesAtExactCheckoutAndPreservesStockMoneyAndHistoricalReads() throws Exception {
        Long id = checkedIn("complete-exact");
        var acceptedId = accepted(id);
        var before = payments.findById(acceptedId).orElseThrow();
        clock.time.set(bookings.findById(id).orElseThrow().getCheckOutAt());
        mvc.perform(complete(owner(), id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"))
                .andExpect(jsonPath("$.data.confirmedPaymentId").doesNotExist())
                .andExpect(jsonPath("$.data.contactEmail").doesNotExist());
        assertEquals(Booking.BookingStatus.COMPLETED, state(id));
        assertEquals(acceptedId, accepted(id));
        assertEquals(before.getPaidAt(), payments.findById(acceptedId).orElseThrow().getPaidAt());
        assertEquals(Payment.PaymentStatus.SUCCESS, payments.findById(acceptedId).orElseThrow().getPaymentStatus());
        heldOnce();
        assertEquals(Booking.BookingStatus.COMPLETED, history(actor, id, 0, 10).bookingStatus());
        assertTrue(gateway.calls.isEmpty());
        assertTrue(refundGateway.calls.isEmpty());
    }

    @Test
    void adminCannotCompleteBeforeCheckoutAndCheckInCannotResurrectCompleted() throws Exception {
        Long id = checkedIn("complete-early");
        var end = bookings.findById(id).orElseThrow().getCheckOutAt();
        clock.time.set(end.minusNanos(1000));
        mvc.perform(complete(admin(), id)).andExpect(status().isConflict());
        assertEquals(Booking.BookingStatus.CHECKED_IN, state(id));
        clock.time.set(end);
        mvc.perform(complete(admin(), id)).andExpect(status().isOk());
        mvc.perform(checkIn(admin(), id)).andExpect(status().isConflict());
        heldOnce();
    }

    @Test
    void completedReplayKeepsUpdatedAtAndAllowsClockMovingBackWithoutNewMutation() {
        Long id = checkedIn("complete-replay");
        var root = bookings.findById(id).orElseThrow();
        clock.time.set(root.getCheckOutAt());
        var first = as(owner(), () -> stays.complete(id));
        var updated = bookings.findById(id).orElseThrow().getUpdatedAt();
        clock.time.set(root.getCheckInAt());
        assertEquals(first, as(admin(), () -> stays.complete(id)));
        assertEquals(updated, bookings.findById(id).orElseThrow().getUpdatedAt());
        heldOnce();
    }

    @Test
    void completeDoesNotAcceptBookerOrUnrelatedPartnerAsOperator() throws Exception {
        Long id = checkedIn("complete-owner");
        clock.time.set(bookings.findById(id).orElseThrow().getCheckOutAt());
        mvc.perform(complete(actor, id)).andExpect(status().isForbidden());
        var wrong = namedUser("wrong-complete@example.com", User.UserRole.PARTNER);
        mvc.perform(complete(wrong, id)).andExpect(status().isNotFound());
        tx.executeWithoutResult(s -> em.find(User.class, actor.getId()).setRole(User.UserRole.PARTNER));
        mvc.perform(post("/api/v1/bookings/" + id + "/complete").with(authentication(UsernamePasswordAuthenticationToken
                .authenticated(actor.getEmail(), "test", List.of(new SimpleGrantedAuthority("ROLE_PARTNER"))))))
                .andExpect(status().isNotFound());
        assertEquals(Booking.BookingStatus.CHECKED_IN, state(id));
        heldOnce();
    }

    @Test
    void suspendedOwnerCannotCompleteButAdminCanServeHiddenStay() throws Exception {
        Long id = checkedIn("complete-hidden");
        clock.time.set(bookings.findById(id).orElseThrow().getCheckOutAt());
        tx.executeWithoutResult(s -> {
            em.find(Partner.class, property.getPartner().getId()).setStatus(Partner.PartnerStatus.SUSPENDED);
            em.find(Property.class, property.getId()).setStatus(Property.PropertyStatus.INACTIVE);
        });
        mvc.perform(complete(owner(), id)).andExpect(status().isNotFound());
        mvc.perform(complete(admin(), id)).andExpect(status().isOk());
        heldOnce();
    }

    @Test
    void lockedOrStaleClaimCannotCompleteEvenWithOldToken() throws Exception {
        Long id = checkedIn("complete-actor");
        clock.time.set(bookings.findById(id).orElseThrow().getCheckOutAt());
        var owner = owner();
        tx.executeWithoutResult(s -> em.find(User.class, owner.getId()).setStatus(User.UserStatus.LOCKED));
        mvc.perform(complete(owner, id)).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/bookings/" + id + "/complete").with(authentication(UsernamePasswordAuthenticationToken
                .authenticated(actor.getEmail(), "test", List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))))))
                .andExpect(status().isForbidden());
        assertEquals(Booking.BookingStatus.CHECKED_IN, state(id));
    }

    @Test
    void invalidStateOrIdDoesNotCompleteAndZeroPriceStayCanComplete() throws Exception {
        tx.executeWithoutResult(
                s -> em.find(RatePlan.class, rate.getId()).setPriceModifierPercent(new java.math.BigDecimal("-100")));
        Long id = order("complete-free");
        var root = bookings.findById(id).orElseThrow();
        clock.time.set(root.getCheckOutAt());
        for (String value : List.of("CONFIRMED", "PENDING", "CANCELLED", "EXPIRED", "NO_SHOW")) {
            jdbc.update("UPDATE bookings SET status=?,expires_at=? WHERE id=?", value,
                    java.sql.Timestamp.from(root.getCheckOutAt()), id);
            mvc.perform(complete(admin(), id)).andExpect(status().isConflict());
            assertEquals(value, state(id).name());
        }
        jdbc.update("UPDATE bookings SET status='CONFIRMED',expires_at=NULL WHERE id=?", id);
        clock.time.set(root.getCheckInAt());
        as(owner(), () -> stays.checkIn(id));
        clock.time.set(root.getCheckOutAt());
        mvc.perform(complete(owner(), id)).andExpect(status().isOk());
        assertEquals(0, payments.count());
        assertNull(accepted(id));
        heldOnce();
        mvc.perform(complete(admin(), 0L)).andExpect(status().isBadRequest());
        mvc.perform(complete(admin(), Long.MAX_VALUE)).andExpect(status().isNotFound());
    }

    @Test
    void simultaneousOwnerAndAdminCompleteReturnSameTerminalResult() throws Exception {
        Long id = checkedIn("complete-race");
        clock.time.set(bookings.findById(id).orElseThrow().getCheckOutAt());
        var owner = owner();
        var admin = admin();
        var values = race(2, i -> as(i == 0 ? owner : admin, () -> stays.complete(id)));
        assertEquals(values.get(0), values.get(1));
        assertEquals(Booking.BookingStatus.COMPLETED, state(id));
        heldOnce();
    }

    @Test
    void rootWaitCrossingCheckoutUsesCurrentTimeAndCompletesAfterLock() throws Exception {
        Long id = checkedIn("complete-wait");
        var end = bookings.findById(id).orElseThrow().getCheckOutAt();
        clock.time.set(end.minusSeconds(1));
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
                var calling = pool.submit(() -> as(admin, () -> stays.complete(id)));
                awaitSqlLockWait();
                clock.time.set(end);
                release.countDown();
                holder.get(10, TimeUnit.SECONDS);
                assertEquals("COMPLETED", calling.get(10, TimeUnit.SECONDS).status());
            } finally {
                release.countDown();
            }
        }
        heldOnce();
    }

    @Test
    void completionFailureRollsBackThenRetryWorksWithoutStockOrPaymentChanges() throws Exception {
        Long id = checkedIn("complete-rollback");
        clock.time.set(bookings.findById(id).orElseThrow().getCheckOutAt());
        var acceptedId = accepted(id);
        jdbc.execute(
                "CREATE TRIGGER complete_fixture_failure BEFORE UPDATE ON bookings FOR EACH ROW BEGIN IF NEW.status='COMPLETED' THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='complete fixture failure'; END IF; END");
        try {
            mvc.perform(complete(owner(), id)).andExpect(status().isConflict());
        } finally {
            jdbc.execute("DROP TRIGGER complete_fixture_failure");
        }
        assertEquals(Booking.BookingStatus.CHECKED_IN, state(id));
        assertEquals(acceptedId, accepted(id));
        heldOnce();
        mvc.perform(complete(owner(), id)).andExpect(status().isOk());
        heldOnce();
    }

    @Test
    void replayStillChecksCurrentOperationalPermission() throws Exception {
        Long id = checkedIn("complete-replay-scope");
        clock.time.set(bookings.findById(id).orElseThrow().getCheckOutAt());
        as(owner(), () -> stays.complete(id));
        tx.executeWithoutResult(
                s -> em.find(Partner.class, property.getPartner().getId()).setStatus(Partner.PartnerStatus.SUSPENDED));
        mvc.perform(complete(owner(), id)).andExpect(status().isNotFound());
        mvc.perform(complete(admin(), id)).andExpect(status().isOk());
        assertEquals(Booking.BookingStatus.COMPLETED, state(id));
        heldOnce();
    }
}
