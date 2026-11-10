package vn.staynest.feature.booking;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.*;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import vn.staynest.feature.booking.dto.*;
import vn.staynest.feature.availability.*;
import vn.staynest.feature.property.Property;
import vn.staynest.feature.rateplan.RatePlan;
import vn.staynest.feature.user.User;
import vn.staynest.exception.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

   
                                                                              
                  
   
@AutoConfigureMockMvc
@Import({ BookingControllerIntegrationTest.ClockConfig.class, vn.staynest.support.JdbcTestHooks.class })
@TestPropertySource(properties = "spring.datasource.hikari.maximum-pool-size=16")
@org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named = "STAYNEST_MYSQL_TEST_URL", matches = ".+")
class BookingControllerIntegrationTest extends BookingModelMySqlIntegrationTest {
    static class TestClock extends Clock {
        final AtomicReference<Instant> time = new AtomicReference<>(Instant.now());

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return Clock.fixed(instant(), zone);
        }

        @Override
        public Instant instant() {
            return time.get();
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class ClockConfig {
        @Bean
        @Primary
        TestClock testClock() {
            return new TestClock();
        }
    }

    @Autowired
    TestClock clock;
    @Autowired
    BookingService bookingService;
    @Autowired
    AvailabilityService capacity;
    @Autowired
    vn.staynest.feature.search.PropertySearchService search;
    @Autowired
    MockMvc mvc;

    @Override
    @BeforeEach
    void fixture() {
        clock.time.set(Instant.now());
        super.fixture();
    }

    CreateBookingRequest request(int quantity) {
        return new CreateBookingRequest(property.getId(), room.getId(), rate.getId(), quantity, quantity * 2, 0, day,
                day.plusDays(3), "Guest", "guest@example.com", "0901234567", null);
    }

    void open(int count) {
        for (int i = 0; i < 3; i++) {
            var row = new RoomAvailability();
            row.setRoomType(room);
            row.setStayDate(day.plusDays(i));
            row.reviseCapacity(count, null);
            persist(row);
        }
    }

    <T> T as(User user, java.util.function.Supplier<T> call) {
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                user.getEmail(), "test", List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()))));
        try {
            return call.get();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    BookingCreateResult create(String key, int quantity) {
        return as(actor, () -> bookingService.create(request(quantity), key));
    }

    List<RoomAvailability> stock() {
        return inventory.findAllByRoomType_IdAndStayDateGreaterThanEqualAndStayDateLessThanOrderByStayDateAsc(
                room.getId(), day, day.plusDays(3));
    }

    @Test
    void partnerPerformanceAndBookingFiltersUsePropertyAndVietnamDate() throws Exception {
        var today = clock.instant().atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toLocalDate();
        clock.time.set(today.atTime(0, 15).atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toInstant());
        open(5);
        var order = create("partner-performance", 2);
        var owner = users.findByEmail("owner@example.com").orElseThrow();
        var partnerAuth = authentication(UsernamePasswordAuthenticationToken.authenticated(
                owner.getEmail(), "test", List.of(new SimpleGrantedAuthority("ROLE_PARTNER"))));
        String path = "/api/v1/partner/properties/" + property.getId() + "/performance";
        mvc.perform(get(path).param("from", today.toString()).param("to", day.toString()).with(partnerAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.roomTypes").value(1))
                .andExpect(jsonPath("$.data.statuses.PENDING").value(1))
                .andExpect(jsonPath("$.data.sales").value(0))
                .andExpect(jsonPath("$.data.days[0].bookings").value(1))
                .andExpect(jsonPath("$.data.days[?(@.date == '" + day + "')].held").value(2));
        mvc.perform(get(path).param("from", today.toString()).param("to", today.plusDays(90).toString()).with(partnerAuth))
                .andExpect(status().isBadRequest());
        mvc.perform(get(path).param("from", today.toString()).param("to", today.toString())
                        .with(authentication(UsernamePasswordAuthenticationToken.authenticated(
                                actor.getEmail(), "test", List.of(new SimpleGrantedAuthority("ROLE_GUEST"))))))
                .andExpect(status().isForbidden());
        var other = user("other-performance@example.com", User.UserRole.PARTNER);
        var otherPartner = new vn.staynest.feature.partneraccount.Partner();
        otherPartner.setUserId(other.getId());
        otherPartner.setCompanyName("Other performance partner");
        otherPartner.setStatus(vn.staynest.feature.partneraccount.Partner.PartnerStatus.ACTIVE);
        persist(otherPartner);
        mvc.perform(get(path).param("from", today.toString()).param("to", today.toString())
                        .with(authentication(UsernamePasswordAuthenticationToken.authenticated(
                                other.getEmail(), "test", List.of(new SimpleGrantedAuthority("ROLE_PARTNER"))))))
                .andExpect(status().isNotFound());
        String bookings = "/api/v1/partner/bookings/property/" + property.getId();
        mvc.perform(get(bookings).param("keyword", "Guest").param("arrival", day.toString()).with(partnerAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.meta.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].id").value(order.booking().id()));
        mvc.perform(get(bookings).param("keyword", "%").with(partnerAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.meta.totalElements").value(0));
    }

    String body(int q) {
        return "{\"propertyId\":" + property.getId() + ",\"roomTypeId\":" + room.getId() + ",\"ratePlanId\":"
                + rate.getId() + ",\"quantity\":" + q + ",\"adults\":" + (q * 2) + ",\"children\":0,\"checkInDate\":\""
                + day + "\",\"checkOutDate\":\"" + day.plusDays(3)
                + "\",\"contactName\":\"Guest\",\"contactEmail\":\"guest@example.com\",\"contactPhone\":\"0901234567\"}";
    }

    MockHttpServletRequestBuilder http(String key, int q) {
        return post("/api/v1/guest/bookings")
                .with(authentication(UsernamePasswordAuthenticationToken.authenticated(actor.getEmail(), "test",
                        List.of(new SimpleGrantedAuthority("ROLE_GUEST")))))
                .contentType(MediaType.APPLICATION_JSON).header("Idempotency-Key", key).content(body(q));
    }

    @Test
    void httpCreates201AndReplays200WithSameIdAndSingleHold() throws Exception {
        open(4);
        mvc.perform(http("http-key", 2)).andExpect(status().isCreated()).andExpect(jsonPath("$.statusCode").value(201))
                .andExpect(jsonPath("$.data.totalPrice").value(3000000))
                .andExpect(jsonPath("$.data.details.length()").value(3))
                .andExpect(jsonPath("$.data.policySnapshot.isRefundable").value(true))
                .andExpect(jsonPath("$.data.requestHash").doesNotExist());
        Long id = bookings.findAll().getFirst().getId();
        mvc.perform(http("http-key", 2)).andExpect(status().isOk()).andExpect(jsonPath("$.data.id").value(id));
        assertEquals(bookings.findById(id).orElseThrow().getExpiresAt(), create("http-key", 2).booking().expiresAt());
        assertEquals(1, bookings.count());
        assertEquals(3, details.count());
        assertEquals(1, snapshots.count());
        stock().forEach(row -> {
            assertEquals(2, row.getRoomsAvailable());
            assertEquals(1L, row.getVersion());
        });
    }

    @Test
    void authenticationHeaderStrictBodyAndLockedActor() throws Exception {
        open(4);
        mvc.perform(post("/api/v1/guest/bookings").contentType(MediaType.APPLICATION_JSON).content(body(1)))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/guest/bookings")
                .with(authentication(UsernamePasswordAuthenticationToken.authenticated(actor.getEmail(), "test",
                        List.of(new SimpleGrantedAuthority("ROLE_GUEST")))))
                .contentType(MediaType.APPLICATION_JSON).content(body(1))).andExpect(status().isBadRequest());
        mvc.perform(http("unsafe", 1).content(body(1).replace("}", ",\"totalPrice\":1}")))
                .andExpect(status().isBadRequest());
        tx.executeWithoutResult(s -> em.find(User.class, actor.getId()).setStatus(User.UserStatus.LOCKED));
        mvc.perform(http("locked", 1)).andExpect(status().isForbidden());
        assertEquals(0, bookings.count());
    }

    @Test
    void changedPayloadWithUsedKeyReturns409WithoutSecondHold() throws Exception {
        open(5);
        create("used", 1);
        mvc.perform(http("used", 2)).andExpect(status().isConflict());
        assertEquals(1, bookings.count());
        stock().forEach(row -> assertEquals(4, row.getRoomsAvailable()));
    }

    @Test
    void separateUsersMayUseSameKeyWithoutSeeingEachOthersBooking() {
        open(2);
        var first = create("same-user-scope", 1);
        var other = user("second-booker@example.com", User.UserRole.GUEST);
        var second = as(other, () -> bookingService.create(request(1), "same-user-scope"));
        assertTrue(second.created());
        assertNotEquals(first.booking().id(), second.booking().id());
        assertEquals(2, bookings.count());
        stock().forEach(row -> assertEquals(0, row.getRoomsAvailable()));
    }

    @Test
    void serverPricesOverrideZeroAndRoundingArePersistedRatherThanClientQuote() {
        open(4);
        tx.executeWithoutResult(s -> {
            em.find(vn.staynest.feature.roomtype.RoomType.class, room.getId()).setBasePrice(new BigDecimal("100"));
            em.find(RatePlan.class, rate.getId()).setPriceModifierPercent(new BigDecimal("0.50"));
            var rows = stock();
            rows.get(1).reviseCapacity(4, new BigDecimal("200"));
            rows.get(2).reviseCapacity(4, BigDecimal.ZERO);
        });
        var result = create("prices", 2);
        assertEquals(new BigDecimal("604"), result.booking().totalPrice());
        assertEquals(List.of(new BigDecimal("101"), new BigDecimal("201"), BigDecimal.ZERO),
                result.booking().details().stream().map(BookingResponse.Night::pricePerNight).toList());
    }

    @Test
    void malformedPayloadMissingCouponAndUnknownRoleAreRejected() throws Exception {
        open(2);
        mvc.perform(http("empty", 1).content("{}")).andExpect(status().isBadRequest());
        mvc.perform(http("past", 1).content(body(1).replace(day.toString(), day.minusYears(1).toString())
                .replace(day.plusDays(3).toString(), day.minusYears(1).plusDays(3).toString())))
                .andExpect(status().isBadRequest());
        mvc.perform(http("coupon", 1).content(body(1).replace("}", ",\"promotionCode\":\"SALE\"}")))
                .andExpect(status().isNotFound());
        mvc.perform(http("rate-missing", 1)
                .content(body(1).replace("\"ratePlanId\":" + rate.getId(), "\"ratePlanId\":" + Long.MAX_VALUE)))
                .andExpect(status().isNotFound());
        mvc.perform(http("role", 1).with(authentication(UsernamePasswordAuthenticationToken
                .authenticated(actor.getEmail(), "test", List.of(new SimpleGrantedAuthority("ROLE_STAFF"))))))
                .andExpect(status().isForbidden());
        assertEquals(0, bookings.count());
        stock().forEach(row -> assertEquals(2, row.getRoomsAvailable()));
    }

    @Test
    void missingOrSoldOutMiddleNightLeavesEverythingUnchanged() {
        open(2);
        jdbc.update("DELETE FROM room_availability WHERE room_type_id=? AND stay_date=?", room.getId(),
                day.plusDays(1));
        assertThrows(InsufficientRoomsException.class, () -> create("missing", 1));
        assertEquals(0, bookings.count());
        stock().forEach(row -> assertEquals(2, row.getRoomsAvailable()));
        var middle = new RoomAvailability();
        middle.setRoomType(room);
        middle.setStayDate(day.plusDays(1));
        middle.reviseCapacity(0, null);
        persist(middle);
        assertThrows(InsufficientRoomsException.class, () -> create("sold", 1));
        assertEquals(0, details.count());
        assertEquals(0, snapshots.count());
    }

    @Test
    void freeOrderConfirmsButStillHoldsExactlyOnce() {
        open(2);
        tx.executeWithoutResult(
                s -> em.find(RatePlan.class, rate.getId()).setPriceModifierPercent(new BigDecimal("-100")));
        var result = create("free", 1);
        assertEquals("CONFIRMED", result.booking().status());
        assertNull(result.booking().expiresAt());
        create("free", 1);
        stock().forEach(row -> assertEquals(1, row.getRoomsAvailable()));
    }

    @Test
    void replayUsesSnapshotEvenAfterCatalogChangeAndPastDates() {
        open(2);
        var first = create("history", 1);
        tx.executeWithoutResult(s -> {
            em.find(Property.class, property.getId()).setStatus(Property.PropertyStatus.INACTIVE);
            em.find(RatePlan.class, rate.getId()).setPriceModifierPercent(new BigDecimal("100"));
        });
        clock.time.set(day.plusDays(5).atStartOfDay(ZoneOffset.UTC).toInstant());
        var replay = create("history", 1);
        assertFalse(replay.created());
        assertEquals(first.booking().id(), replay.booking().id());
        assertEquals(first.booking().totalPrice(), replay.booking().totalPrice());
        assertEquals("EXPIRED", replay.booking().status());
        stock().forEach(row -> assertEquals(2, row.getRoomsAvailable()));
    }

    @Test
    void expiryAtBoundaryReturnsStockOnceEvenWithConcurrentReplays() throws Exception {
        open(2);
        var first = create("expiry", 1);
        clock.time.set(first.booking().expiresAt());
        var results = race(2, i -> create("expiry", 1));
        results.forEach(result -> assertEquals("EXPIRED", result.booking().status()));
        stock().forEach(row -> assertEquals(2, row.getRoomsAvailable()));
        assertEquals(1, bookings.count());
    }

    @Test
    void tenDifferentKeysCompeteForLastRoomAcrossThreeNights() throws Exception {
        open(1);
        var outcomes = race(10, i -> {
            try {
                return create("race-" + i, 1).created();
            } catch (InsufficientRoomsException expected) {
                return false;
            }
        });
        assertEquals(1, outcomes.stream().filter(Boolean::booleanValue).count());
        assertEquals(1, bookings.count());
        assertEquals(3, details.count());
        assertEquals(1, snapshots.count());
        stock().forEach(row -> assertEquals(0, row.getRoomsAvailable()));
    }

    @Test
    void tenSameKeyRequestsReturnOneBookingAndOneHold() throws Exception {
        open(1);
        var results = race(10, i -> create("shared-key", 1));
        assertEquals(1, results.stream().filter(BookingCreateResult::created).count());
        assertEquals(1, results.stream().map(result -> result.booking().id()).distinct().count());
        assertEquals(1, bookings.count());
        stock().forEach(row -> assertEquals(0, row.getRoomsAvailable()));
    }

    <T> List<T> race(int count, java.util.function.IntFunction<T> action) throws Exception {
        var ready = new CountDownLatch(count);
        var start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(count)) {
            var results = new ArrayList<Future<T>>();
            for (int i = 0; i < count; i++) {
                final int index = i;
                results.add(pool.submit(() -> {
                    ready.countDown();
                    assertTrue(start.await(10, TimeUnit.SECONDS));
                    return action.apply(index);
                }));
            }
            assertTrue(ready.await(10, TimeUnit.SECONDS));
            start.countDown();
            var values = new ArrayList<T>();
            for (var result : results) {
                values.add(result.get(30, TimeUnit.SECONDS));
            }
            return values;
        }
    }

    @Test
    void failureAfterInventoryAndRootWriteRollsBackWholeOrder() {
        open(3);
        jdbc.execute(
                "CREATE TRIGGER booking_test_failure BEFORE INSERT ON booking_policy_snapshots FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='injected snapshot failure'");
        try {
            assertThrows(ResourceConflictException.class, () -> create("rollback-api", 2));
        } finally {
            jdbc.execute("DROP TRIGGER IF EXISTS booking_test_failure");
        }
        assertEquals(0, bookings.count());
        assertEquals(0, details.count());
        assertEquals(0, snapshots.count());
        stock().forEach(row -> {
            assertEquals(3, row.getRoomsAvailable());
            assertEquals(0L, row.getVersion());
        });
    }

    @Test
    void actualSearchCanBecomeUnavailableBeforeBooking() {
        open(1);
        var response = search.search(new vn.staynest.feature.search.dto.PropertySearchRequest("Hanoi", day,
                day.plusDays(3), 2, 0, 1, null, null, null, null, 0, 10, null));
        assertEquals(1, response.meta().totalElements());
        create("winner", 1);
        assertThrows(InsufficientRoomsException.class, () -> create("late", 1));
        assertEquals(1, bookings.count());
    }

    @Test
    void capacityUpdateAndBookingAreSafeInBothLockOrders() throws Exception {
        for (boolean bookingFirst : new boolean[] { true, false }) {
            if (inventory.count() > 0) {
                snapshots.deleteAllInBatch();
                details.deleteAllInBatch();
                bookings.deleteAllInBatch();
                inventory.deleteAllInBatch();
            }
            open(1);
            var reached = new CountDownLatch(1);
            var proceed = new CountDownLatch(1);
            try (var pool = Executors.newFixedThreadPool(2)) {
                var first = pool.submit(() -> {
                    vn.staynest.support.JdbcTestHooks.AFTER_INVENTORY_UPDATE.set(() -> {
                        reached.countDown();
                        try {
                            assertTrue(proceed.await(10, TimeUnit.SECONDS));
                        } catch (InterruptedException ex) {
                            Thread.currentThread().interrupt();
                            throw new RuntimeException(ex);
                        }
                    });
                    try {
                        return bookingFirst ? create("capacity-book", 1) : resize(0);
                    } finally {
                        vn.staynest.support.JdbcTestHooks.AFTER_INVENTORY_UPDATE.remove();
                    }
                });
                assertTrue(reached.await(10, TimeUnit.SECONDS));
                var attempted = new CountDownLatch(1);
                var second = pool.submit(() -> {
                    attempted.countDown();
                    if (bookingFirst) {
                        try {
                            return resize(0);
                        } catch (ResourceConflictException expected) {
                            return null;
                        }
                    }
                    try {
                        return create("capacity-late", 1);
                    } catch (InsufficientRoomsException expected) {
                        return null;
                    }
                });
                assertTrue(attempted.await(5, TimeUnit.SECONDS));
                long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
                boolean waited = false;
                while (System.nanoTime() < until) {
                    if (jdbc.queryForObject("SELECT COUNT(*) FROM performance_schema.data_lock_waits",
                            Long.class) > 0) {
                        waited = true;
                        break;
                    }
                    Thread.sleep(25);
                }
                assertTrue(waited, "Second transaction must really wait on MySQL");
                proceed.countDown();
                first.get(25, TimeUnit.SECONDS);
                second.get(25, TimeUnit.SECONDS);
                assertEquals(bookingFirst ? 1 : 0, bookings.count());
                stock().forEach(row -> assertTrue(
                        row.getRoomsAvailable() >= 0 && row.getRoomsAvailable() <= row.getTotalRooms()));
                if (bookingFirst) {
                    assertThrows(ResourceConflictException.class, () -> resize(0));
                    stock().forEach(row -> {
                        assertEquals(1, row.getTotalRooms());
                        assertEquals(0, row.getRoomsAvailable());
                    });
                }
            } finally {
                proceed.countDown();
            }
        }
    }

    Object resize(int total) {
        var owner = users.findByEmail("owner@example.com").orElseThrow();
        return as(owner,
                () -> capacity.bulk(new vn.staynest.feature.availability.dto.BulkAvailabilityRequest(room.getId(),
                        stock().stream()
                                .map(row -> new vn.staynest.feature.availability.dto.BulkAvailabilityRequest.Item(
                                        row.getStayDate(), total, null, row.getVersion()))
                                .toList())));
    }

    @Test
    void actualUniqueFailureRollsBackBeforeReadingWinnerWithDifferentPayload() throws Exception {
        open(2);
        var secondRoom = new vn.staynest.feature.roomtype.RoomType();
        secondRoom.setProperty(property);
        secondRoom.setName("Second room");
        secondRoom.setMaxAdults(2);
        secondRoom.setMaxChildren(1);
        secondRoom.setBasePrice(BigDecimal.TEN);
        secondRoom.setStatus(vn.staynest.feature.roomtype.RoomType.RoomStatus.ACTIVE);
        persist(secondRoom);
        var secondRate = new RatePlan();
        secondRate.setRoomType(secondRoom);
        secondRate.setCancellationPolicy(policy);
        secondRate.setName("Second rate");
        secondRate.setStatus(RatePlan.RateStatus.ACTIVE);
        persist(secondRate);
        for (int i = 0; i < 3; i++) {
            var row = new RoomAvailability();
            row.setRoomType(secondRoom);
            row.setStayDate(day.plusDays(i));
            row.reviseCapacity(2, null);
            persist(row);
        }
        var barrier = new CyclicBarrier(2);
        var outcomes = race(2, index -> {
            vn.staynest.support.JdbcTestHooks.BEFORE_BOOKING_INSERT.set(() -> {
                try {
                    barrier.await(10, TimeUnit.SECONDS);
                } catch (Exception ex) {
                    throw new AssertionError(ex);
                }
            });
            try {
                CreateBookingRequest input = index == 0 ? request(1)
                        : new CreateBookingRequest(property.getId(), secondRoom.getId(), secondRate.getId(), 1, 2, 0,
                                day, day.plusDays(3), "Guest", "guest@example.com", "0901234567", null);
                try {
                    return as(actor, () -> bookingService.create(input, "cross-room-key")).created();
                } catch (ResourceConflictException expected) {
                    return false;
                }
            } finally {
                vn.staynest.support.JdbcTestHooks.BEFORE_BOOKING_INSERT.remove();
            }
        });
        assertEquals(1, outcomes.stream().filter(Boolean::booleanValue).count());
        assertEquals(1, bookings.count());
        assertEquals(3, details.count());
        assertEquals(1, snapshots.count());
        assertEquals(3, inventory.findAll().stream().filter(row -> row.getRoomsAvailable() == 1).count());
        assertEquals(3, inventory.findAll().stream().filter(row -> row.getRoomsAvailable() == 2).count());
    }

    @Test
    void catalogWriterWaitsWhileBookingSnapshotsPolicyAndPrice() throws Exception {
        open(3);
        var reached = new CountDownLatch(1);
        var proceed = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var booking = pool.submit(() -> {
                vn.staynest.support.JdbcTestHooks.AFTER_INVENTORY_UPDATE.set(() -> {
                    reached.countDown();
                    try {
                        assertTrue(proceed.await(10, TimeUnit.SECONDS));
                    } catch (InterruptedException ex) {
                        throw new RuntimeException(ex);
                    }
                });
                try {
                    return create("old-price", 1);
                } finally {
                    vn.staynest.support.JdbcTestHooks.AFTER_INVENTORY_UPDATE.remove();
                }
            });
            try {
                assertTrue(reached.await(10, TimeUnit.SECONDS));
                var writer = pool.submit(() -> tx.executeWithoutResult(s -> {
                    var source = policies.findLockedById(policy.getId()).orElseThrow();
                    source.setName("Changed after booking");
                    source.setPenaltyPercent(new BigDecimal("100"));
                    em.find(RatePlan.class, rate.getId()).setPriceModifierPercent(new BigDecimal("100"));
                }));
                long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
                boolean waited = false;
                while (System.nanoTime() < until) {
                    if (jdbc.queryForObject("SELECT COUNT(*) FROM performance_schema.data_lock_waits",
                            Long.class) > 0) {
                        waited = true;
                        break;
                    }
                    Thread.sleep(25);
                }
                assertTrue(waited);
                proceed.countDown();
                var first = booking.get(20, TimeUnit.SECONDS);
                writer.get(20, TimeUnit.SECONDS);
                assertEquals(new BigDecimal("1500000"), first.booking().totalPrice());
                assertEquals("Snapshot source", first.booking().policySnapshot().policyName());
                var next = create("new-price", 1);
                assertEquals(new BigDecimal("3000000"), next.booking().totalPrice());
                assertEquals("Changed after booking", next.booking().policySnapshot().policyName());
            } finally {
                proceed.countDown();
            }
        }
    }

    @Test
    void cutoffAfterWaitingForRowLockRollsBackWithoutHold() throws Exception {
        open(2);
        clock.time.set(day.atTime(13, 59, 59).atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toInstant());
        var locked = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var holder = pool.submit(() -> tx.executeWithoutResult(s -> {
                inventory.findLockedByRoomType_IdAndStayDate(room.getId(), day).orElseThrow();
                locked.countDown();
                try {
                    assertTrue(release.await(10, TimeUnit.SECONDS));
                } catch (InterruptedException ex) {
                    throw new RuntimeException(ex);
                }
            }));
            try {
                assertTrue(locked.await(10, TimeUnit.SECONDS));
                var waiting = pool.submit(() -> assertThrows(InvalidRequestException.class, () -> create("cutoff", 1)));
                long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
                boolean observed = false;
                while (System.nanoTime() < until) {
                    if (jdbc.queryForObject("SELECT COUNT(*) FROM performance_schema.data_lock_waits",
                            Long.class) > 0) {
                        observed = true;
                        break;
                    }
                    Thread.sleep(25);
                }
                assertTrue(observed);
                clock.time.set(day.atTime(14, 0).atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toInstant());
                release.countDown();
                holder.get(10, TimeUnit.SECONDS);
                waiting.get(15, TimeUnit.SECONDS);
            } finally {
                release.countDown();
            }
        }
        assertEquals(0, bookings.count());
        stock().forEach(row -> assertEquals(2, row.getRoomsAvailable()));
    }
}
