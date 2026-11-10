package vn.staynest.feature.booking;

import vn.staynest.feature.payment.gateway.PaymentGateway;

import java.util.List;
import java.util.concurrent.*;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import vn.staynest.exception.*;
import vn.staynest.feature.payment.*;
import vn.staynest.feature.payment.dto.PaymentHistoryResponse;
import vn.staynest.feature.user.User;
import vn.staynest.feature.partneraccount.Partner;
import vn.staynest.feature.property.Property;
import vn.staynest.support.JdbcTestHooks;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@AutoConfigureMockMvc
@Import({ BookingControllerIntegrationTest.ClockConfig.class, JdbcTestHooks.class,
        PaymentInitiationMySqlIntegrationTest.GatewayConfig.class })
@org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named = "STAYNEST_MYSQL_TEST_URL", matches = ".+")
class PaymentHistoryMySqlIntegrationTest extends PaymentInitiationMySqlIntegrationTest {
    @Autowired
    PaymentHistoryService histories;

    PaymentHistoryResponse history(User viewer, Long id, int page, int size) {
        return as(viewer, () -> histories.history(id, page, size, "id,desc"));
    }

    org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder historyHttp(User viewer, Long id) {
        return getAs(viewer, "/api/v1/guest/payments/booking/" + id);
    }

    @Test
    void authorizedBookingWithoutAttemptsReturnsEmptyPageIncludingZeroPriceConfirmed() throws Exception {
        Long id = order("empty-history");
        var result = history(actor, id, 0, 10);
        assertEquals(0, result.attempts().meta().totalElements());
        assertTrue(result.attempts().content().isEmpty());
        assertNull(result.acceptedPaymentId());
        mvc.perform(historyHttp(actor, id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.bookingStatus").value("PENDING"));
        tx.executeWithoutResult(s -> em.find(vn.staynest.feature.rateplan.RatePlan.class, rate.getId())
                .setPriceModifierPercent(new java.math.BigDecimal("-100")));
        Long free = create("free-history", 1).booking().id();
        assertEquals(Booking.BookingStatus.CONFIRMED, history(actor, free, 0, 10).bookingStatus());
        assertTrue(gateway.calls.isEmpty());
    }

    @Test
    void pagingCountsOnlyRequestedBookingAndNewestIdComesFirst() {
        Long id = order("paged-history");
        var a = attempt(id, "a", Payment.PaymentMethod.VNPAY);
        failed(a);
        var b = attempt(id, "b", Payment.PaymentMethod.MOMO);
        failed(b);
        var c = attempt(id, "c", Payment.PaymentMethod.VNPAY);
        Long other = create("other-history", 1).booking().id();
        attempt(other, "unrelated", Payment.PaymentMethod.VNPAY);
        var page = history(actor, id, 0, 1);
        assertEquals(3, page.attempts().meta().totalElements());
        assertEquals(3, page.attempts().meta().totalPages());
        assertEquals(c.getId(), page.attempts().content().getFirst().paymentId());
        assertEquals(b.getId(), history(actor, id, 1, 1).attempts().content().getFirst().paymentId());
        assertEquals(a.getId(), history(actor, id, 2, 1).attempts().content().getFirst().paymentId());
        var empty = history(actor, id, 10, 1);
        assertEquals(3, empty.attempts().meta().totalElements());
        assertTrue(empty.attempts().content().isEmpty());
    }

    @Test
    void roleMatrixAndHistoryProjectionNeverExposeContactRefsKeysOrCheckoutUrl() throws Exception {
        Long id = order("private-history");
        initiate(actor, id, "private-key");
        for (User viewer : List.of(actor, owner(), admin())) {
            mvc.perform(historyHttp(viewer, id)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.attempts.meta.totalElements").value(1))
                    .andExpect(jsonPath("$.data.contactEmail").doesNotExist())
                    .andExpect(jsonPath("$.data.attempts.content[0].requestHash").doesNotExist())
                    .andExpect(jsonPath("$.data.attempts.content[0].idempotencyKey").doesNotExist())
                    .andExpect(jsonPath("$.data.attempts.content[0].requestRef").doesNotExist())
                    .andExpect(jsonPath("$.data.attempts.content[0].transactionRef").doesNotExist())
                    .andExpect(jsonPath("$.data.attempts.content[0].refundRef").doesNotExist())
                    .andExpect(jsonPath("$.data.attempts.content[0].paymentUrl").doesNotExist())
                    .andExpect(jsonPath("$.data.attempts.content[0].booking").doesNotExist());
        }
        for (User wrong : List.of(namedUser("wrong-history@example.com", User.UserRole.GUEST),
                namedUser("wrong-owner-history@example.com", User.UserRole.PARTNER))) {
            mvc.perform(historyHttp(wrong, id)).andExpect(status().isNotFound());
        }
    }

    @Test
    void staleAdminClaimAndLockedActorCannotReadOtherPaymentHistory() throws Exception {
        Long id = order("history-claims");
        var wrong = namedUser("old-admin-history@example.com", User.UserRole.GUEST);
        mvc.perform(get("/api/v1/admin/payments/booking/" + id).with(authentication(UsernamePasswordAuthenticationToken
                .authenticated(wrong.getEmail(), "test", List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))))))
                .andExpect(status().isNotFound());
        tx.executeWithoutResult(s -> em.find(User.class, actor.getId()).setStatus(User.UserStatus.LOCKED));
        mvc.perform(historyHttp(actor, id)).andExpect(status().isForbidden());
    }

    @Test
    void suspendedOperatorLosesOperationalViewButBookerAndAdminKeepHistoricalAccess() throws Exception {
        Long id = order("hidden-payment-history");
        initiate(actor, id, "key");
        Long self = as(owner(), () -> bookingService.create(request(1), "owner-history")).booking().id();
        tx.executeWithoutResult(s -> {
            em.find(Partner.class, property.getPartner().getId()).setStatus(Partner.PartnerStatus.SUSPENDED);
            em.find(Property.class, property.getId()).setStatus(Property.PropertyStatus.INACTIVE);
        });
        assertEquals(1, history(actor, id, 0, 10).attempts().meta().totalElements());
        assertEquals(1, history(admin(), id, 0, 10).attempts().meta().totalElements());
        mvc.perform(historyHttp(owner(), id)).andExpect(status().isNotFound());
        assertEquals(self, history(owner(), self, 0, 10).bookingId());
    }

    @Test
    void refundProgressReadsStoredFieldsWithoutPretendingAnAcceptedPaymentExists() {
        Long id = order("refund-history");
        var p = attempt(id, "fixture", Payment.PaymentMethod.VNPAY);
        jdbc.update(
                "UPDATE payments SET payment_status='REFUND_FAILED',paid_at=?,refund_amount=500000,refund_reason='LATE_PAYMENT' WHERE id=?",
                java.sql.Timestamp.from(clock.instant()), p.getId());
        var result = history(actor, id, 0, 10);
        var view = result.attempts().content().getFirst();
        assertEquals(Payment.PaymentStatus.REFUND_FAILED, view.paymentStatus());
        assertEquals(new java.math.BigDecimal("500000"), view.refundAmount());
        assertEquals(Payment.RefundReason.LATE_PAYMENT, view.refundReason());
        assertNotNull(view.paidAt());
        assertNull(view.refundedAt());
        assertNull(result.acceptedPaymentId());
        assertEquals(Booking.BookingStatus.PENDING, state(id));
        assertEquals(Payment.PaymentStatus.REFUND_FAILED,
                payments.findById(p.getId()).orElseThrow().getPaymentStatus());
    }

    @Test
    void overdueHistoryExpiresBookingOnceButDoesNotMarkUnknownPaymentFailed() {
        Long id = order("history-expiry");
        gateway.action = r -> PaymentGateway.Result.unknown();
        initiate(actor, id, "key");
        clock.time.set(bookings.findById(id).orElseThrow().getExpiresAt());
        assertEquals(Booking.BookingStatus.EXPIRED, history(actor, id, 0, 10).bookingStatus());
        released(5);
        history(actor, id, 0, 10);
        worker.runBatch(50);
        released(5);
        assertEquals(Payment.PaymentStatus.PENDING, payments.findAll().getFirst().getPaymentStatus());
        assertEquals(1, gateway.calls.size());
    }

    @Test
    void unauthorizedOverdueHistoryNeverReleasesInventory() {
        Long id = order("private-due-history");
        var wrong = namedUser("wrong-due-history@example.com", User.UserRole.GUEST);
        clock.time.set(bookings.findById(id).orElseThrow().getExpiresAt());
        assertThrows(ResourceNotFoundException.class, () -> history(wrong, id, 0, 10));
        assertEquals(Booking.BookingStatus.PENDING, state(id));
        stock().forEach(row -> {
            assertEquals(4, row.getRoomsAvailable());
            assertEquals(1L, row.getVersion());
        });
    }

    @Test
    void historyJobBookingReadAndReplayAtSameDeadlineReleaseOnlyOnce() throws Exception {
        Long id = order("combined-history-expiry");
        attempt(id, "payment", Payment.PaymentMethod.VNPAY);
        clock.time.set(bookings.findById(id).orElseThrow().getExpiresAt());
        race(4, i -> {
            if (i == 0) {
                return history(actor, id, 0, 10);
            }
            if (i == 1) {
                return worker.runBatch(50);
            }
            if (i == 2) {
                return view(actor, id);
            }
            return create("combined-history-expiry", 1);
        });
        released(5);
        assertEquals(Payment.PaymentStatus.PENDING, payments.findAll().getFirst().getPaymentStatus());
    }

    @Test
    void expiryFailureDuringHistoryRollsBackRootStockAndVersionThenRetryWorks() {
        Long id = order("history-rollback");
        attempt(id, "p", Payment.PaymentMethod.VNPAY);
        clock.time.set(bookings.findById(id).orElseThrow().getExpiresAt());
        jdbc.execute(
                "CREATE TRIGGER history_expiry_failure BEFORE UPDATE ON room_availability FOR EACH ROW BEGIN IF NEW.stay_date='"
                        + day.plusDays(1)
                        + "' THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='history expiry fixture failure'; END IF; END");
        try {
            assertThrows(ResourceConflictException.class, () -> history(actor, id, 0, 10));
        } finally {
            jdbc.execute("DROP TRIGGER IF EXISTS history_expiry_failure");
        }
        assertEquals(Booking.BookingStatus.PENDING, state(id));
        stock().forEach(row -> {
            assertEquals(4, row.getRoomsAvailable());
            assertEquals(1L, row.getVersion());
        });
        assertEquals(Booking.BookingStatus.EXPIRED, history(actor, id, 0, 10).bookingStatus());
        released(5);
        assertEquals(Payment.PaymentStatus.PENDING, payments.findAll().getFirst().getPaymentStatus());
    }

    @Test
    void normalProjectionLoadsNoPaymentEntitiesOrWritesAndHasBoundedQueryCount() {
        Long id = order("projection-history");
        for (int i = 0; i < 10; i++) {
            var p = attempt(id, "history-" + i, Payment.PaymentMethod.VNPAY);
            failed(p);
        }
        var stats = em.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        stats.setStatisticsEnabled(true);
        stats.clear();
        try {
            assertEquals(10, history(actor, id, 0, 10).attempts().content().size());
            assertTrue(stats.getPrepareStatementCount() <= 8);
            assertEquals(0, stats.getEntityStatistics(Payment.class.getName()).getLoadCount());
            assertEquals(0, stats.getEntityUpdateCount());
            assertEquals(0, stats.getEntityInsertCount());
        } finally {
            stats.setStatisticsEnabled(false);
        }
    }

    @Test
    void normalHistoryDoesNotWaitForRootWriteLockAndRejectsBadPageBounds() throws Exception {
        Long id = order("history-no-write-lock");
        var held = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var holder = pool.submit(() -> tx.executeWithoutResult(s -> {
                bookings.findLockedById(id).orElseThrow();
                pause(held, release);
            }));
            try {
                assertTrue(held.await(10, TimeUnit.SECONDS));
                var reader = pool.submit(() -> history(actor, id, 0, 10));
                assertEquals(id, reader.get(5, TimeUnit.SECONDS).bookingId());
                release.countDown();
                holder.get(10, TimeUnit.SECONDS);
            } finally {
                release.countDown();
            }
        }
        for (String[] pair : new String[][] { { "page", "-1" }, { "size", "51" }, { "sort", "amount,desc" },
                { "page", Integer.toString(Integer.MAX_VALUE) } }) {
            mvc.perform(historyHttp(actor, id).param(pair[0], pair[1])).andExpect(status().isBadRequest());
        }
        mvc.perform(historyHttp(actor, 0L)).andExpect(status().isBadRequest());
        mvc.perform(historyHttp(actor, Long.MAX_VALUE)).andExpect(status().isNotFound());
    }

    @Test
    void countAndPageShareSnapshotWhenNewAttemptCommitsBetweenQueries() throws Exception {
        Long id = order("history-snapshot");
        for (int i = 0; i < 3; i++) {
            var p = attempt(id, "before-" + i, Payment.PaymentMethod.VNPAY);
            failed(p);
        }
        var counted = new CountDownLatch(1);
        var proceed = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var reader = pool.submit(() -> {
                JdbcTestHooks.AFTER_PAYMENT_HISTORY_COUNT.set(() -> pause(counted, proceed));
                try {
                    return history(actor, id, 0, 10);
                } finally {
                    JdbcTestHooks.AFTER_PAYMENT_HISTORY_COUNT.remove();
                }
            });
            try {
                assertTrue(counted.await(10, TimeUnit.SECONDS));
                var writer = pool.submit(() -> attempt(id, "after-count", Payment.PaymentMethod.VNPAY));
                writer.get(5, TimeUnit.SECONDS);
                proceed.countDown();
                var old = reader.get(10, TimeUnit.SECONDS);
                assertEquals(3, old.attempts().meta().totalElements());
                assertEquals(3, old.attempts().content().size());
            } finally {
                proceed.countDown();
            }
        }
        assertEquals(4, history(actor, id, 0, 10).attempts().meta().totalElements());
    }
}
