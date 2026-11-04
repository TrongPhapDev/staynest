package vn.staynest.feature.booking;

import java.math.BigDecimal;
import java.time.Instant;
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
import vn.staynest.feature.stats.*;
import vn.staynest.support.JdbcTestHooks;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@AutoConfigureMockMvc
@Import({ BookingControllerIntegrationTest.ClockConfig.class, JdbcTestHooks.class,
        PaymentInitiationMySqlIntegrationTest.GatewayConfig.class, PaymentResultMySqlIntegrationTest.EventConfig.class,
        RefundMySqlIntegrationTest.RefundConfig.class })
@org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named = "STAYNEST_MYSQL_TEST_URL", matches = ".+")
class AdminStatsMySqlIntegrationTest extends BookingNoShowMySqlIntegrationTest {
    @Autowired
    AdminStatsService stats;
    final Instant from = Instant.parse("2026-10-01T00:00:00Z"), to = Instant.parse("2026-11-01T00:00:00Z");

    AdminStatsResponse report(Instant start, Instant end) {
        return as(admin(), () -> stats.report(start.toString(), end.toString()));
    }

    org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder statsAs(User user) {
        return statsAs(user, from.toString(), to.toString());
    }

    org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder statsAs(User user, String start,
            String end) {
        return get("/api/v1/admin/stats").param("from", start).param("to", end)
                .with(authentication(UsernamePasswordAuthenticationToken.authenticated(user.getEmail(), "test",
                        List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole())))));
    }

    void bookingTime(Long id, Instant time) {
        jdbc.update("UPDATE bookings SET created_at=? WHERE id=?", java.sql.Timestamp.from(time), id);
    }

    Payment financialFixture(Long id, String key, String state, Instant paid, String amount, String refund,
            Instant refunded) {
        var p = attempt(id, key, Payment.PaymentMethod.VNPAY);
        jdbc.update("UPDATE payments SET payment_status=?,amount=?,paid_at=?,refund_amount=?,refunded_at=? WHERE id=?",
                state, new BigDecimal(amount), paid == null ? null : java.sql.Timestamp.from(paid),
                new BigDecimal(refund), refunded == null ? null : java.sql.Timestamp.from(refunded), p.getId());
        return p;
    }

    @Test
    void emptyRangeReturnsZeroMoneyAndAllSevenStatusKeys() throws Exception {
        var result = report(from, to);
        assertEquals(7, result.bookingCountByStatus().size());
        assertTrue(result.bookingCountByStatus().values().stream().allMatch(v -> v == 0));
        assertEquals(0, result.grossPaid().signum());
        assertEquals(0, result.refundsPaid().signum());
        assertEquals(0, result.netCollected().signum());
        mvc.perform(statsAs(admin())).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.bookingCountByStatus.NO_SHOW").value(0))
                .andExpect(jsonPath("$.data.payments").doesNotExist());
    }

    @Test
    void aggregatesReceivedAttemptsWithoutBookingJoinAndSeparatesRefundDate() {
        Long id = order("stats-money");
        bookingTime(id, from);
        financialFixture(id, "a", "SUCCESS", from, "100", "0", null);
        financialFixture(id, "b", "REFUND_PENDING", from.plusSeconds(1), "200", "200", null);
        financialFixture(id, "c", "REFUNDED", from.plusSeconds(2), "300", "120", to.minusSeconds(1));
        financialFixture(id, "d", "REFUND_FAILED", from.plusSeconds(3), "400", "400", null);
        financialFixture(id, "e", "FAILED", from, "500", "0", null);
        financialFixture(id, "f", "PENDING", from, "600", "0", null);
        var r = report(from, to);
        assertEquals(new BigDecimal("1000"), r.grossPaid());
        assertEquals(new BigDecimal("120"), r.refundsPaid());
        assertEquals(new BigDecimal("880"), r.netCollected());
        assertEquals(1, r.bookingCountByStatus().values().stream().mapToLong(Long::longValue).sum());
    }

    @Test
    void inclusiveFromExclusiveToBoundariesApplyIndependentlyToMoneyAndBookings() {
        Long a = order("stats-bounds-a");
        Long b = create("stats-bounds-b", 1).booking().id();
        bookingTime(a, from);
        bookingTime(b, to);
        financialFixture(a, "a", "SUCCESS", from, "100", "0", null);
        financialFixture(a, "b", "SUCCESS", to, "200", "0", null);
        financialFixture(a, "c", "REFUNDED", from.minusSeconds(1), "300", "50", from);
        financialFixture(a, "d", "REFUNDED", from.minusSeconds(2), "400", "60", to);
        var r = report(from, to);
        assertEquals(new BigDecimal("100"), r.grossPaid());
        assertEquals(new BigDecimal("50"), r.refundsPaid());
        assertEquals(1, r.bookingCountByStatus().values().stream().mapToLong(Long::longValue).sum());
    }

    @Test
    void refundOfEarlierPeriodCanMakeCurrentNetNegative() {
        Long id = order("stats-negative");
        bookingTime(id, from.minusSeconds(1));
        financialFixture(id, "refund", "REFUNDED", from.minusSeconds(1), "100", "80", from);
        var r = report(from, to);
        assertEquals(0, r.grossPaid().signum());
        assertEquals(new BigDecimal("80"), r.refundsPaid());
        assertEquals(new BigDecimal("-80"), r.netCollected());
        assertEquals(0, r.bookingCountByStatus().values().stream().mapToLong(Long::longValue).sum());
    }

    @Test
    void effectiveExpiryCountUsesAsOfWithoutExpiringOrReleasingInventory() {
        Long id = order("stats-due");
        bookingTime(id, from);
        clock.time.set(bookings.findById(id).orElseThrow().getExpiresAt());
        var r = report(from, to);
        assertEquals(1L, r.bookingCountByStatus().get(Booking.BookingStatus.EXPIRED));
        assertEquals(0L, r.bookingCountByStatus().get(Booking.BookingStatus.PENDING));
        assertEquals(Booking.BookingStatus.PENDING, state(id));
        heldOnce();
        assertTrue(gateway.calls.isEmpty());
        assertTrue(refundGateway.calls.isEmpty());
    }

    @Test
    void countsAreCurrentStatesOfCreatedCohortNotHistoricalTransitionCounts() {
        Long id = order("stats-state");
        bookingTime(id, from);
        jdbc.update("UPDATE bookings SET status='NO_SHOW' WHERE id=?", id);
        var r = report(from, to);
        assertEquals(1L, r.bookingCountByStatus().get(Booking.BookingStatus.NO_SHOW));
        assertEquals(0L, r.bookingCountByStatus().get(Booking.BookingStatus.CONFIRMED));
    }

    @Test
    void actualAdminGetsReportButBookerPartnerStaleClaimAndLockedAdminAreDenied() throws Exception {
        order("stats-security");
        for (var user : List.of(actor, owner())) {
            mvc.perform(statsAs(user)).andExpect(status().isForbidden());
        }
        mvc.perform(get("/api/v1/admin/stats").param("from", from.toString()).param("to", to.toString())
                .with(authentication(UsernamePasswordAuthenticationToken.authenticated(actor.getEmail(), "test",
                        List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))))))
                .andExpect(status().isForbidden());
        var admin = admin();
        mvc.perform(statsAs(admin)).andExpect(status().isOk());
        tx.executeWithoutResult(s -> em.find(User.class, admin.getId()).setStatus(User.UserStatus.LOCKED));
        mvc.perform(statsAs(admin)).andExpect(status().isForbidden());
    }

    @Test
    void malformedMissingReversedAndOverlongRangesAre400() throws Exception {
        var admin = admin();
        for (String invalid : List.of("garbage", "2026-10-01", "2026-10-01T00:00:00",
                "2026-10-01T00:00:00.000000001Z")) {
            mvc.perform(statsAs(admin, invalid, to.toString())).andExpect(status().isBadRequest());
        }
        mvc.perform(statsAs(admin, to.toString(), from.toString())).andExpect(status().isBadRequest());
        mvc.perform(statsAs(admin, from.toString(), from.plusSeconds(367L * 86400).toString()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void repeatableReadKeepsGrossAndRefundTotalsInSameSnapshotAcrossConcurrentRefund() throws Exception {
        var p = cancelled("stats-snapshot");
        var admin = admin();
        var start = clock.instant().truncatedTo(java.time.temporal.ChronoUnit.MICROS).minusSeconds(10);
        var end = clock.instant().truncatedTo(java.time.temporal.ChronoUnit.MICROS).plusSeconds(10);
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var expectedRefund = loaded(p).getRefundAmount();
        try (var pool = Executors.newSingleThreadExecutor()) {
            var reading = pool.submit(() -> {
                JdbcTestHooks.AFTER_STATS_GROSS.set(() -> pause(entered, release));
                try {
                    return as(admin, () -> stats.report(start.toString(), end.toString()));
                } finally {
                    JdbcTestHooks.AFTER_STATS_GROSS.remove();
                }
            });
            try {
                assertTrue(entered.await(10, TimeUnit.SECONDS));
                refunds.process(p.getId());
                release.countDown();
                var before = reading.get(10, TimeUnit.SECONDS);
                assertEquals(p.getAmount(), before.grossPaid());
                assertEquals(0, before.refundsPaid().signum());
            } finally {
                release.countDown();
            }
        }
        var after = as(admin, () -> stats.report(start.toString(), end.toString()));
        assertEquals(expectedRefund, after.refundsPaid());
        assertEquals(Payment.PaymentStatus.REFUNDED, loaded(p).getPaymentStatus());
        released(5);
    }
}
