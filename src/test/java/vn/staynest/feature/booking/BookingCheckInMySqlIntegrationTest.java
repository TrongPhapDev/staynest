package vn.staynest.feature.booking;

import java.util.List;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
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
class BookingCheckInMySqlIntegrationTest extends RefundDispatchMySqlIntegrationTest {
    @Autowired
    BookingStayService stays;

    org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder checkIn(User user, Long id) {
        return post("/api/v1/bookings/" + id + "/check-in")
                .with(authentication(UsernamePasswordAuthenticationToken.authenticated(user.getEmail(), "test",
                        List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole())))));
    }

    Long ready(String key) {
        Long id = order(key);
        paid(id);
        clock.time.set(bookings.findById(id).orElseThrow().getCheckInAt());
        return id;
    }

    @Test
    void ownerChecksInAtExactCheckInAndLeavesInventoryPaymentAndAcceptedUntouched() throws Exception {
        Long id = ready("checkin-owner");
        Long payment = accepted(id);
        var before = payments.findById(payment).orElseThrow();
        mvc.perform(checkIn(owner(), id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CHECKED_IN"))
                .andExpect(jsonPath("$.data.propertyId").value(property.getId()))
                .andExpect(jsonPath("$.data.contactEmail").doesNotExist())
                .andExpect(jsonPath("$.data.confirmedPaymentId").doesNotExist());
        assertEquals(Booking.BookingStatus.CHECKED_IN, state(id));
        assertEquals(payment, accepted(id));
        heldOnce();
        var after = payments.findById(payment).orElseThrow();
        assertEquals(before.getPaidAt(), after.getPaidAt());
        assertEquals(Payment.PaymentStatus.SUCCESS, after.getPaymentStatus());
        assertTrue(gateway.calls.isEmpty());
        assertTrue(refundGateway.calls.isEmpty());
    }

    @Test
    void firstCheckInBeforeArrivalOrAtCheckoutIs409EvenForAdmin() throws Exception {
        Long id = ready("checkin-window");
        var root = bookings.findById(id).orElseThrow();
        clock.time.set(root.getCheckInAt().minusNanos(1000));
        mvc.perform(checkIn(admin(), id)).andExpect(status().isConflict());
        clock.time.set(root.getCheckOutAt());
        mvc.perform(checkIn(admin(), id)).andExpect(status().isConflict());
        assertEquals(Booking.BookingStatus.CONFIRMED, state(id));
        heldOnce();
    }

    @Test
    void repeatCheckedInAfterCheckoutReturnsSameResultWithoutAnotherUpdate() {
        Long id = ready("checkin-replay");
        var first = as(owner(), () -> stays.checkIn(id));
        var updated = bookings.findById(id).orElseThrow().getUpdatedAt();
        clock.time.set(first.checkOutAt().plusSeconds(100));
        assertEquals(first, as(admin(), () -> stays.checkIn(id)));
        assertEquals(updated, bookings.findById(id).orElseThrow().getUpdatedAt());
        heldOnce();
    }

    @Test
    void guestBookerAndDifferentPartnerCannotCheckIn() throws Exception {
        Long id = ready("checkin-scope");
        mvc.perform(checkIn(actor, id)).andExpect(status().isForbidden());
        var wrong = namedUser("wrong-checkin@example.com", User.UserRole.PARTNER);
        mvc.perform(checkIn(wrong, id)).andExpect(status().isNotFound());
        tx.executeWithoutResult(s -> em.find(User.class, actor.getId()).setRole(User.UserRole.PARTNER));
        mvc.perform(post("/api/v1/bookings/" + id + "/check-in").with(authentication(UsernamePasswordAuthenticationToken
                .authenticated(actor.getEmail(), "test", List.of(new SimpleGrantedAuthority("ROLE_PARTNER"))))))
                .andExpect(status().isNotFound());
        assertEquals(Booking.BookingStatus.CONFIRMED, state(id));
        heldOnce();
    }

    @Test
    void suspendedPartnerCannotOperateButAdminCanServeHiddenHistoricalBooking() throws Exception {
        Long id = ready("checkin-hidden");
        tx.executeWithoutResult(s -> {
            em.find(Partner.class, property.getPartner().getId()).setStatus(Partner.PartnerStatus.SUSPENDED);
            em.find(Property.class, property.getId()).setStatus(Property.PropertyStatus.INACTIVE);
        });
        mvc.perform(checkIn(owner(), id)).andExpect(status().isNotFound());
        mvc.perform(checkIn(admin(), id)).andExpect(status().isOk());
        heldOnce();
    }

    @Test
    void hiddenPropertyDoesNotBlockActiveOwnerFromServingExistingBooking() throws Exception {
        Long id = ready("checkin-hidden-active-owner");
        tx.executeWithoutResult(
                s -> em.find(Property.class, property.getId()).setStatus(Property.PropertyStatus.INACTIVE));
        mvc.perform(checkIn(owner(), id)).andExpect(status().isOk());
        heldOnce();
    }

    @Test
    void lockedActorAndStaleAdminClaimAreDeniedFromCurrentDatabaseRole() throws Exception {
        Long id = ready("checkin-actor");
        var owner = owner();
        tx.executeWithoutResult(s -> em.find(User.class, owner.getId()).setStatus(User.UserStatus.LOCKED));
        mvc.perform(checkIn(owner, id)).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/bookings/" + id + "/check-in").with(authentication(UsernamePasswordAuthenticationToken
                .authenticated(actor.getEmail(), "test", List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))))))
                .andExpect(status().isForbidden());
        assertEquals(Booking.BookingStatus.CONFIRMED, state(id));
    }

    @Test
    void zeroPriceConfirmedCanCheckInWithoutPayment() throws Exception {
        tx.executeWithoutResult(
                s -> em.find(RatePlan.class, rate.getId()).setPriceModifierPercent(new java.math.BigDecimal("-100")));
        Long id = order("checkin-free");
        clock.time.set(bookings.findById(id).orElseThrow().getCheckInAt());
        mvc.perform(checkIn(owner(), id)).andExpect(status().isOk());
        assertEquals(0, payments.count());
        assertNull(accepted(id));
        heldOnce();
    }

    @Test
    void nonConfirmedStatesAndInvalidMissingIdCannotBeCheckedIn() throws Exception {
        Long id = order("checkin-state");
        clock.time.set(bookings.findById(id).orElseThrow().getCheckInAt());
        for (String value : List.of("PENDING", "CANCELLED", "EXPIRED", "COMPLETED", "NO_SHOW")) {
            jdbc.update("UPDATE bookings SET status=? WHERE id=?", value, id);
            mvc.perform(checkIn(admin(), id)).andExpect(status().isConflict());
            assertEquals(value, state(id).name());
        }
        mvc.perform(checkIn(admin(), 0L)).andExpect(status().isBadRequest());
        mvc.perform(checkIn(admin(), Long.MAX_VALUE)).andExpect(status().isNotFound());
        heldOnce();
    }

    @Test
    void simultaneousOwnerAndAdminCheckInWriteTransitionOnlyOnce() throws Exception {
        Long id = ready("checkin-race");
        var owner = owner();
        var admin = admin();
        var results = race(2, i -> as(i == 0 ? owner : admin, () -> stays.checkIn(id)));
        assertEquals(results.get(0), results.get(1));
        assertEquals(Booking.BookingStatus.CHECKED_IN, state(id));
        heldOnce();
    }

    @Test
    void rootLockWaitCrossingCheckoutRejectsInsteadOfUsingEarlierRequestTime() throws Exception {
        Long id = ready("checkin-checkout-wait");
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
                var calling = pool.submit(
                        () -> as(admin, () -> assertThrows(vn.staynest.exception.ResourceConflictException.class,
                                () -> stays.checkIn(id))));
                awaitSqlLockWait();
                clock.time.set(end);
                release.countDown();
                holder.get(10, TimeUnit.SECONDS);
                calling.get(10, TimeUnit.SECONDS);
            } finally {
                release.countDown();
            }
        }
        assertEquals(Booking.BookingStatus.CONFIRMED, state(id));
        heldOnce();
    }

    @Test
    void suspensionCommittedWhileCheckInWaitsIsObservedBeforeRootWrite() throws Exception {
        Long id = ready("checkin-suspend-wait");
        var owner = owner();
        var held = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var holder = pool.submit(() -> tx.executeWithoutResult(s -> {
                var p = partners.findLockedById(property.getPartner().getId()).orElseThrow();
                p.setStatus(Partner.PartnerStatus.SUSPENDED);
                partners.flush();
                pause(held, release);
            }));
            try {
                assertTrue(held.await(10, TimeUnit.SECONDS));
                var calling = pool.submit(
                        () -> as(owner, () -> assertThrows(vn.staynest.exception.ResourceNotFoundException.class,
                                () -> stays.checkIn(id))));
                awaitSqlLockWait();
                release.countDown();
                holder.get(10, TimeUnit.SECONDS);
                calling.get(10, TimeUnit.SECONDS);
            } finally {
                release.countDown();
            }
        }
        assertEquals(Booking.BookingStatus.CONFIRMED, state(id));
        heldOnce();
    }

    @Test
    void databaseFailureRollsBackCheckInAndRetryWorksWithoutMoneyOrInventoryChanges() throws Exception {
        Long id = ready("checkin-rollback");
        jdbc.execute(
                "CREATE TRIGGER checkin_fixture_failure BEFORE UPDATE ON bookings FOR EACH ROW BEGIN IF NEW.status='CHECKED_IN' THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='checkin fixture failure'; END IF; END");
        try {
            mvc.perform(checkIn(owner(), id)).andExpect(status().isConflict());
        } finally {
            jdbc.execute("DROP TRIGGER checkin_fixture_failure");
        }
        assertEquals(Booking.BookingStatus.CONFIRMED, state(id));
        heldOnce();
        mvc.perform(checkIn(owner(), id)).andExpect(status().isOk());
        heldOnce();
    }
}
