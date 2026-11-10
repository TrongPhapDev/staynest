package vn.staynest.feature.booking;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import vn.staynest.exception.*;
import vn.staynest.feature.booking.dto.*;
import vn.staynest.feature.user.User;
import vn.staynest.feature.property.Property;
import vn.staynest.feature.partneraccount.Partner;
import vn.staynest.feature.rateplan.RatePlan;
import vn.staynest.support.JdbcTestHooks;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

   
                                                                              
                           
   
@AutoConfigureMockMvc
@Import({ BookingControllerIntegrationTest.ClockConfig.class, JdbcTestHooks.class })
@org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named = "STAYNEST_MYSQL_TEST_URL", matches = ".+")
class BookingCancellationIntegrationTest extends BookingReadIntegrationTest {
    @Autowired
    BookingCancellationService cancellation;
    @Autowired
    BookingExpiryWorker worker;
    @Autowired
    BookingExpiryTransactions expiryTransactions;

    BookingCancellationResponse cancel(User user, Long id, String reason) {
        return as(user, () -> cancellation.cancel(id, new CancelBookingRequest(reason)));
    }

    Booking.BookingStatus state(Long id) {
        return bookings.findById(id).orElseThrow().getStatus();
    }

    void released(int capacity) {
        stock().forEach(row -> {
            assertEquals(capacity, row.getRoomsAvailable());
            assertEquals(2L, row.getVersion());
        });
    }

    MockHttpServletRequestBuilder cancelAs(User user, Long id, String reason) {
        return post("/api/v1/" + (user.getRole() == User.UserRole.ADMIN ? "admin" : "guest") + "/bookings/" + id + "/cancel")
                .with(authentication(UsernamePasswordAuthenticationToken.authenticated(user.getEmail(), "test",
                        List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole())))))
                .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"" + reason + "\"}");
    }

    @Test
    void cancelReleasesEveryNightOnceAndRepeatPreservesFirstReasonAndTime() throws Exception {
        open(5);
        var order = create("cancel-once", 2).booking();
        var result = cancel(actor, order.id(), "  Changed plan  ");
        assertEquals("CANCELLED", result.booking().status());
        assertEquals("Changed plan", result.cancelReason());
        assertEquals(clock.instant().truncatedTo(java.time.temporal.ChronoUnit.MICROS), result.cancelledAt());
        assertEquals(BigDecimal.ZERO, result.refundAmount());
        assertNull(result.paymentStatus());
        released(5);
        clock.time.set(clock.instant().plusSeconds(1));
        var repeat = cancel(actor, order.id(), "Another reason");
        assertEquals(result.cancelledAt(), repeat.cancelledAt());
        assertEquals(result.cancelReason(), repeat.cancelReason());
        released(5);
        assertEquals("CANCELLED", create("cancel-once", 2).booking().status());
        released(5);
        mvc.perform(cancelAs(actor, order.id(), "Again")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.booking.status").value("CANCELLED"))
                .andExpect(jsonPath("$.data.cancelReason").value("Changed plan"))
                .andExpect(jsonPath("$.data.refundAmount").value(0));
    }

    @Test
    void onlyBookerOrDatabaseAdminMayCancelNotOperationalPartnerOrStaleClaim() throws Exception {
        open(5);
        Long id = create("cancel-permissions", 1).booking().id();
        var wrong = namedUser("stranger@example.com", User.UserRole.GUEST);
        for (User viewer : List.of(wrong, owner())) {
            mvc.perform(cancelAs(viewer, id, "No")).andExpect(status().is(viewer.getRole() == User.UserRole.PARTNER ? 403 : 404));
        }
        mvc.perform(post("/api/v1/admin/bookings/" + id + "/cancel")
                .with(authentication(UsernamePasswordAuthenticationToken.authenticated(wrong.getEmail(), "test",
                        List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))))
                .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"Fake admin\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(cancelAs(actor, Long.MAX_VALUE, "Missing")).andExpect(status().isNotFound());
        assertEquals(Booking.BookingStatus.PENDING, state(id));
        assertEquals("CANCELLED", cancel(admin(), id, "Admin support").booking().status());
        released(5);
    }

    @Test
    void hiddenCatalogDoesNotPreventBookerCancelButLockedActorIsDenied() throws Exception {
        open(5);
        Long id = create("hidden-cancel", 1).booking().id();
        tx.executeWithoutResult(s -> {
            em.find(Property.class, property.getId()).setStatus(Property.PropertyStatus.INACTIVE);
            em.find(Partner.class, property.getPartner().getId()).setStatus(Partner.PartnerStatus.SUSPENDED);
            em.find(User.class, actor.getId()).setStatus(User.UserStatus.LOCKED);
        });
        mvc.perform(cancelAs(actor, id, "Locked")).andExpect(status().isForbidden());
        assertEquals(Booking.BookingStatus.PENDING, state(id));
        tx.executeWithoutResult(s -> em.find(User.class, actor.getId()).setStatus(User.UserStatus.ACTIVE));
        assertEquals("CANCELLED", cancel(actor, id, "Hidden is okay").booking().status());
        released(5);
    }

    @Test
    void checkedInCompletedAndNoShowCannotReleaseInventory() throws Exception {
        open(4);
        tx.executeWithoutResult(
                s -> em.find(RatePlan.class, rate.getId()).setPriceModifierPercent(new BigDecimal("-100")));
        Long id = create("confirmed-cancel", 1).booking().id();
        for (String value : List.of("CHECKED_IN", "COMPLETED", "NO_SHOW")) {
            jdbc.update("UPDATE bookings SET status=? WHERE id=?", value, id);
            mvc.perform(cancelAs(actor, id, "Not supported yet")).andExpect(status().isConflict());
            assertEquals(value, state(id).name());
            stock().forEach(row -> {
                assertEquals(3, row.getRoomsAvailable());
                assertEquals(1L, row.getVersion());
            });
        }
    }

    @Test
    void deadlineEqualityCommitsExpiryBeforeReturning409AndRepeatDoesNotReleaseAgain() throws Exception {
        open(3);
        var order = create("due-cancel", 1).booking();
        clock.time.set(order.expiresAt());
        mvc.perform(cancelAs(actor, order.id(), "Too late")).andExpect(status().isConflict());
        assertEquals(Booking.BookingStatus.EXPIRED, state(order.id()));
        released(3);
        assertNull(bookings.findById(order.id()).orElseThrow().getCancelledAt());
        assertNull(bookings.findById(order.id()).orElseThrow().getCancelReason());
        mvc.perform(cancelAs(actor, order.id(), "Again")).andExpect(status().isConflict());
        released(3);
    }

    @Test
    void twoCancelRequestsReturnSameCancellationWithoutDoubleRelease() throws Exception {
        open(3);
        Long id = create("two-cancel", 1).booking().id();
        var results = race(2, i -> cancel(actor, id, "Reason " + i));
        assertEquals(results.get(0).cancelReason(), results.get(1).cancelReason());
        assertEquals(results.get(0).cancelledAt(), results.get(1).cancelledAt());
        released(3);
    }

    @Test
    void workerUsesBoundedBatchAndStableOldestFirstSelection() {
        open(6);
        var a = create("batch-a", 1).booking();
        create("batch-b", 1);
        create("batch-c", 1);
        var expected = bookings.findAll().stream().map(Booking::getId).sorted().toList();
        clock.time.set(a.expiresAt());
        assertEquals(expected.subList(0, 2), expiryTransactions.candidates(2));
        assertEquals(new BookingExpiryWorker.BatchResult(2, 2, 0), worker.runBatch(2));
        assertEquals(new BookingExpiryWorker.BatchResult(1, 1, 0), worker.runBatch(2));
        assertEquals(new BookingExpiryWorker.BatchResult(0, 0, 0), worker.runBatch(2));
        stock().forEach(row -> assertEquals(6, row.getRoomsAvailable()));
    }

    @Test
    void twoWorkersSameCandidatesExpireExactlyOnce() throws Exception {
        open(4);
        var order = create("two-workers", 1).booking();
        clock.time.set(order.expiresAt());
        var results = race(2, i -> worker.runBatch(50));
        assertEquals(1, results.stream().mapToInt(BookingExpiryWorker.BatchResult::expired).sum());
        assertEquals(0, results.stream().mapToInt(BookingExpiryWorker.BatchResult::failed).sum());
        assertEquals(Booking.BookingStatus.EXPIRED, state(order.id()));
        released(4);
        assertEquals(0, worker.runBatch(50).expired());
        released(4);
    }

    @Test
    void cancelWorkerGetAndReplayAtDeadlineShareOneRelease() throws Exception {
        open(4);
        var order = create("all-expiry", 1).booking();
        clock.time.set(order.expiresAt());
        race(4, i -> {
            if (i == 0) {
                assertThrows(ResourceConflictException.class, () -> cancel(actor, order.id(), "Due"));
                return "conflict";
            }
            if (i == 1) {
                return worker.runBatch(50);
            }
            if (i == 2) {
                return view(actor, order.id());
            }
            return create("all-expiry", 1);
        });
        assertEquals(Booking.BookingStatus.EXPIRED, state(order.id()));
        released(4);
    }

    @Test
    void cancellationFailureOnMiddleNightRollsBackStatusMetadataStockAndVersion() {
        open(4);
        Long id = create("cancel-rollback", 1).booking().id();
        jdbc.execute(
                "CREATE TRIGGER cancel_failure BEFORE UPDATE ON room_availability FOR EACH ROW BEGIN IF NEW.stay_date='"
                        + day.plusDays(1)
                        + "' THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='cancel fixture failure'; END IF; END");
        try {
            assertThrows(ResourceConflictException.class, () -> cancel(actor, id, "Rollback"));
        } finally {
            jdbc.execute("DROP TRIGGER IF EXISTS cancel_failure");
        }
        var root = bookings.findById(id).orElseThrow();
        assertEquals(Booking.BookingStatus.PENDING, root.getStatus());
        assertNull(root.getCancelledAt());
        assertNull(root.getCancelReason());
        stock().forEach(row -> {
            assertEquals(3, row.getRoomsAvailable());
            assertEquals(1L, row.getVersion());
        });
        assertEquals("CANCELLED", cancel(actor, id, "Retry").booking().status());
        released(4);
    }

    @Test
    void oneWorkerFailureRollsBackOnlyThatBookingAndLaterBookingCommits() {
        open(4);
        var first = create("bad-expiry", 1).booking();
        var other = otherCatalog();
        var second = otherOrder(actor, other, "good-expiry").booking();
        clock.time.set(first.expiresAt());
        jdbc.execute(
                "CREATE TRIGGER worker_failure BEFORE UPDATE ON room_availability FOR EACH ROW BEGIN IF NEW.room_type_id="
                        + room.getId() + " AND NEW.stay_date='" + day.plusDays(1)
                        + "' THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='worker fixture failure'; END IF; END");
        try {
            assertEquals(new BookingExpiryWorker.BatchResult(2, 1, 1), worker.runBatch(50));
        } finally {
            jdbc.execute("DROP TRIGGER IF EXISTS worker_failure");
        }
        assertEquals(Booking.BookingStatus.PENDING, state(first.id()));
        assertEquals(Booking.BookingStatus.EXPIRED, state(second.id()));
        stock().forEach(row -> {
            assertEquals(3, row.getRoomsAvailable());
            assertEquals(1L, row.getVersion());
        });
        inventory
                .findAllByRoomType_IdAndStayDateGreaterThanEqualAndStayDateLessThanOrderByStayDateAsc(
                        other.room().getId(), day, day.plusDays(3))
                .forEach(row -> {
                    assertEquals(5, row.getRoomsAvailable());
                    assertEquals(2L, row.getVersion());
                });
        assertEquals(new BookingExpiryWorker.BatchResult(1, 1, 0), worker.runBatch(50));
        released(4);
    }

    @Test
    void cancelOwnsRootFirstWorkerWaitsThenObservesCancelled() throws Exception {
        open(4);
        var order = create("cancel-first", 1).booking();
        var held = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> {
                JdbcTestHooks.AFTER_INVENTORY_UPDATE.set(() -> pause(held, release));
                try {
                    return cancel(actor, order.id(), "Before expiry");
                } finally {
                    JdbcTestHooks.AFTER_INVENTORY_UPDATE.remove();
                }
            });
            try {
                assertTrue(held.await(10, TimeUnit.SECONDS));
                clock.time.set(order.expiresAt());
                var second = pool.submit(() -> worker.runBatch(50));
                awaitSqlLockWait();
                release.countDown();
                assertEquals("CANCELLED", first.get(15, TimeUnit.SECONDS).booking().status());
                assertEquals(0, second.get(15, TimeUnit.SECONDS).expired());
            } finally {
                release.countDown();
            }
        }
        assertEquals(Booking.BookingStatus.CANCELLED, state(order.id()));
        released(4);
    }

    @Test
    void workerOwnsRootFirstCancelWaitsThenReturnsConflict() throws Exception {
        open(4);
        var order = create("expiry-first", 1).booking();
        clock.time.set(order.expiresAt());
        var held = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> {
                JdbcTestHooks.AFTER_INVENTORY_UPDATE.set(() -> pause(held, release));
                try {
                    return worker.runBatch(50);
                } finally {
                    JdbcTestHooks.AFTER_INVENTORY_UPDATE.remove();
                }
            });
            try {
                assertTrue(held.await(10, TimeUnit.SECONDS));
                var second = pool.submit(
                        () -> assertThrows(ResourceConflictException.class, () -> cancel(actor, order.id(), "Late")));
                awaitSqlLockWait();
                release.countDown();
                assertEquals(1, first.get(15, TimeUnit.SECONDS).expired());
                second.get(15, TimeUnit.SECONDS);
            } finally {
                release.countDown();
            }
        }
        assertEquals(Booking.BookingStatus.EXPIRED, state(order.id()));
        released(4);
    }

    @Test
    void cancelWaitingForInventoryPastDeadlineExpiresInsteadOfCancelling() throws Exception {
        open(4);
        var order = create("wait-inventory", 1).booking();
        clock.time.set(order.expiresAt().minus(Duration.ofSeconds(1)));
        var held = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var holder = pool.submit(() -> tx.executeWithoutResult(s -> {
                inventory.findLockedByRoomType_IdAndStayDate(room.getId(), day).orElseThrow();
                pause(held, release);
            }));
            try {
                assertTrue(held.await(10, TimeUnit.SECONDS));
                var waiting = pool.submit(() -> assertThrows(ResourceConflictException.class,
                        () -> cancel(actor, order.id(), "Waited too long")));
                awaitSqlLockWait();
                clock.time.set(order.expiresAt());
                release.countDown();
                holder.get(10, TimeUnit.SECONDS);
                waiting.get(15, TimeUnit.SECONDS);
            } finally {
                release.countDown();
            }
        }
        assertEquals(Booking.BookingStatus.EXPIRED, state(order.id()));
        released(4);
    }

    @Test
    void staleOrFutureCandidateIsRecheckedUnderLock() {
        open(4);
        var order = create("not-yet-due", 1).booking();
        clock.time.set(order.expiresAt().minusNanos(1000));
        assertEquals(List.of(), expiryTransactions.candidates(50));
        assertFalse(expiryTransactions.expire(order.id()));
        assertFalse(expiryTransactions.expire(Long.MAX_VALUE));
        stock().forEach(row -> {
            assertEquals(3, row.getRoomsAvailable());
            assertEquals(1L, row.getVersion());
        });
        cancel(actor, order.id(), "Just in time");
        clock.time.set(order.expiresAt());
        assertFalse(expiryTransactions.expire(order.id()));
        released(4);
    }

    @Test
    void internalWorkerCleansDueBookingsForLockedUsersAndSuspendedCatalog() {
        open(3);
        var order = create("locked-booker", 1).booking();
        tx.executeWithoutResult(s -> {
            em.find(User.class, actor.getId()).setStatus(User.UserStatus.LOCKED);
            em.find(Partner.class, property.getPartner().getId()).setStatus(Partner.PartnerStatus.SUSPENDED);
        });
        clock.time.set(order.expiresAt());
        assertEquals(new BookingExpiryWorker.BatchResult(1, 1, 0), worker.runBatch(50));
        released(3);
    }

    void pause(CountDownLatch reached, CountDownLatch release) {
        reached.countDown();
        try {
            assertTrue(release.await(10, TimeUnit.SECONDS));
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new AssertionError(ex);
        }
    }

    void awaitSqlLockWait() throws InterruptedException {
        long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (System.nanoTime() < until) {
            if (jdbc.queryForObject("SELECT COUNT(*) FROM performance_schema.data_lock_waits", Long.class) > 0) {
                return;
            }
            Thread.sleep(25);
        }
        fail("Expected a real MySQL row lock wait");
    }
}
