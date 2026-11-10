package vn.staynest.feature.booking;
import vn.staynest.feature.booking.dto.*;

import static org.junit.jupiter.api.Assertions.*;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import vn.staynest.exception.ResourceConflictException;
import vn.staynest.feature.availability.*;
import vn.staynest.feature.booking.dto.CreateBookingRequest;
import vn.staynest.feature.cancellationpolicy.*;
import vn.staynest.feature.partneraccount.*;
import vn.staynest.feature.property.*;
import vn.staynest.feature.rateplan.*;
import vn.staynest.feature.roomtype.*;
import vn.staynest.feature.user.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import java.util.concurrent.*;

@org.springframework.test.annotation.DirtiesContext(classMode = org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
@SpringBootTest(
        properties = {
            "spring.jpa.hibernate.ddl-auto=create-drop",
            "spring.jpa.show-sql=false",
            "spring.sql.init.mode=never",
            "app.seed-data=false",
            "spring.jpa.open-in-view=false",
            "app.booking.expiry.enabled=false",
            "app.payment.refund.enabled=false"
        })
@ActiveProfiles("promotion-booking-it")
@EnabledIfEnvironmentVariable(named = "STAYNEST_MYSQL_TEST_URL", matches = ".+")
class PromotionBookingMySqlIntegrationTest {
    @DynamicPropertySource
    static void isolated(DynamicPropertyRegistry registry) {
        String url = System.getenv("STAYNEST_MYSQL_TEST_URL");
        if (url == null
                || !url.matches(
                        "jdbc:mysql://127\\.0\\.0\\.1:[0-9]{4,5}/staynest_inventory_it(?:\\?.*)?")
                || url.startsWith("jdbc:mysql://127.0.0.1:3306/")) {
            throw new IllegalStateException("Refusing unsafe Booking test datasource");
        }
        registry.add("spring.datasource.url", () -> url);
        registry.add("spring.datasource.username", () -> "root");
        registry.add(
                "spring.datasource.password",
                () ->
                        java.util.Objects.toString(
                                System.getenv("STAYNEST_MYSQL_TEST_PASSWORD"), ""));
    }

    @Autowired BookingRepository bookings;
    @Autowired BookingDetailRepository details;
    @Autowired BookingPolicySnapshotRepository snapshots;
    @Autowired RatePlanRepository rates;
    @Autowired RoomAvailabilityRepository inventory;
    @Autowired RoomTypeRepository rooms;
    @Autowired PropertyRepository properties;
    @Autowired PartnerRepository partners;
    @Autowired UserRepository users;
    @Autowired CancellationPolicyRepository policies;
    @Autowired BookingRequestValidator validator;
    @Autowired BookingDraftFactory factory;
    @Autowired EntityManager em;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager transactionManager;
    TransactionTemplate tx;
    User actor;
    Property property;
    RoomType room;
    RatePlan rate;
    CancellationPolicy policy;
    LocalDate day;

    @BeforeEach
    void fixture() {
        tx = new TransactionTemplate(transactionManager);
        tx.executeWithoutResult(
                s -> {
                    snapshots.deleteAllInBatch();
                    details.deleteAllInBatch();
                    bookings.deleteAllInBatch();
                    rates.deleteAllInBatch();
                    inventory.deleteAllInBatch();
                    rooms.deleteAllInBatch();
                    properties.deleteAllInBatch();
                    partners.deleteAllInBatch();
                    policies.deleteAllInBatch();
                    users.deleteAllInBatch();
                });
        jdbc.update("DELETE FROM promotions");
        actor = user("booker@example.com", User.UserRole.GUEST);
        var owner = user("owner@example.com", User.UserRole.PARTNER);
        var partner = new Partner();
        partner.setUserId(owner.getId());
        partner.setCompanyName("Test partner");
        partner.setStatus(Partner.PartnerStatus.ACTIVE);
        persist(partner);
        property = new Property();
        property.setPartner(partner);
        property.setName("Test property");
        property.setCity("Hanoi");
        property.setAddress("Fixture");
        property.setPropertyType(Property.PropertyType.HOTEL);
        property.setStatus(Property.PropertyStatus.ACTIVE);
        property.markPublished();
        persist(property);
        room = new RoomType();
        room.setProperty(property);
        room.setName("Test room");
        room.setMaxAdults(2);
        room.setMaxChildren(1);
        room.setBasePrice(new BigDecimal("500000"));
        room.setStatus(RoomType.RoomStatus.ACTIVE);
        persist(room);
        policy = new CancellationPolicy();
        policy.setName("Snapshot source");
        policy.setFreeCancelBeforeHours(24);
        policy.setPenaltyPercent(new BigDecimal("20.50"));
        policy.setStatus(CancellationPolicy.PolicyStatus.ACTIVE);
        persist(policy);
        rate = new RatePlan();
        rate.setRoomType(room);
        rate.setCancellationPolicy(policy);
        rate.setName("Test rate");
        rate.setRefundable(true);
        rate.setStatus(RatePlan.RateStatus.ACTIVE);
        persist(rate);
        day = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(1);
    }

    <T> T persist(T entity) {
        tx.executeWithoutResult(
                s -> {
                    em.persist(entity);
                    em.flush();
                });
        return entity;
    }

    User user(String email, User.UserRole role) {
        var user = new User();
        user.setEmail(email);
        user.setFullName("Fixture");
        user.setPasswordHash("test-only");
        user.setRole(role);
        return persist(user);
    }

    BookingDraft draft(User user, String key, BigDecimal price) {
        var command =
                validator.validate(
                        new CreateBookingRequest(
                                property.getId(),
                                room.getId(),
                                rate.getId(),
                                2,
                                4,
                                2,
                                day,
                                day.plusDays(3),
                                "Guest",
                                "guest@example.com",
                                "0901234567",
                                null),
                        key);
        return factory.create(
                user,
                property,
                room,
                rate,
                command,
                List.of(
                        new BookingNightPrice(day, price),
                        new BookingNightPrice(day.plusDays(1), price),
                        new BookingNightPrice(day.plusDays(2), price)),
                Instant.now());
    }

    Long save(BookingDraft draft) {
        return tx.execute(
                s -> {
                    bookings.saveAndFlush(draft.booking());
                    details.saveAllAndFlush(draft.details());
                    snapshots.saveAndFlush(draft.policySnapshot());
                    return draft.booking().getId();
                });
    }

    @Autowired vn.staynest.feature.promotion.PromotionService promotions;
    @Autowired BookingService bookingService;
    @Autowired BookingExpiration expiration;

    <T> T as(User user, java.util.function.Supplier<T> call) {
        org.springframework.security.core.context.SecurityContextHolder.getContext()
                .setAuthentication(
                        org.springframework.security.authentication
                                .UsernamePasswordAuthenticationToken.authenticated(
                                user.getEmail(),
                                "test",
                                java.util.List.of(
                                        new org.springframework.security.core.authority
                                                .SimpleGrantedAuthority(
                                                "ROLE_" + user.getRole().name()))));
        try {
            return call.get();
        } finally {
            org.springframework.security.core.context.SecurityContextHolder.clearContext();
        }
    }

    Long coupon(String value, Integer limit) {
        User admin = user("coupon-admin@example.com", User.UserRole.ADMIN);
        var request =
                new vn.staynest.feature.promotion.dto.PromotionRequest(
                        "SALE",
                        vn.staynest.feature.promotion.Promotion.Type.PERCENT,
                        new BigDecimal(value),
                        null,
                        day.minusDays(2),
                        day.plusDays(2),
                        limit,
                        vn.staynest.feature.promotion.Promotion.Status.ACTIVE);
        return as(admin, () -> promotions.create(request)).id();
    }

    void open() {
        for (int i = 0; i < 3; i++) {
            var row = new RoomAvailability();
            row.setRoomType(room);
            row.setStayDate(day.plusDays(i));
            row.reviseCapacity(4, null);
            persist(row);
        }
    }

    BookingCreateResult create(String key) {
        var r =
                new CreateBookingRequest(
                        property.getId(),
                        room.getId(),
                        rate.getId(),
                        1,
                        2,
                        0,
                        day,
                        day.plusDays(3),
                        "Guest",
                        "guest@example.com",
                        "0901234567",
                        " sale ");
        return as(actor, () -> bookingService.create(r, key));
    }

    int used(Long id) {
        return jdbc.queryForObject(
                "SELECT used_count FROM promotions WHERE id=?", Integer.class, id);
    }

    void terminate(Long id, boolean due, boolean confirmed) {
        tx.executeWithoutResult(
                s -> {
                    var root = bookings.findLockedById(id).orElseThrow();
                    var lines = details.findAllByBooking_IdOrderByStayDateAsc(id);
                    if (due) {
                        jdbc.update(
                                "UPDATE bookings SET expires_at=? WHERE id=?",
                                java.sql.Timestamp.from(Instant.now().minusSeconds(1)),
                                id);
                        em.refresh(root);
                        expiration.expireLocked(root, lines);
                    } else if (confirmed) {
                        expiration.cancelConfirmedLocked(root, lines, "test cancellation");
                    } else {
                        expiration.cancelPendingLocked(root, lines, "test cancellation");
                    }
                });
    }

    @Test
    void bookingSnapshotsDiscountAndReplayDoesNotSpendAgain() {
        open();
        Long promo = coupon("10", 2);
        var first = create("coupon-key");
        assertEquals(new BigDecimal("150000"), first.booking().discountAmount());
        assertEquals(new BigDecimal("1350000"), first.booking().totalPrice());
        assertEquals(1, used(promo));
        jdbc.update("UPDATE promotions SET status='INACTIVE',value=50 WHERE id=?", promo);
        var replay = create("coupon-key");
        assertFalse(replay.created());
        assertEquals(first.booking().id(), replay.booking().id());
        assertEquals(first.booking().discountAmount(), replay.booking().discountAmount());
        assertEquals(1, used(promo));
    }

    @Test
    void pendingCancelReturnsSlotAndInventoryOnlyOnce() {
        open();
        Long promo = coupon("10", 1);
        Long id = create("cancel-coupon").booking().id();
        terminate(id, false, false);
        terminate(id, false, false);
        assertEquals(0, used(promo));
        assertEquals(
                12,
                jdbc.queryForObject(
                        "SELECT SUM(rooms_available) FROM room_availability", Integer.class));
        assertEquals("CANCELLED", bookings.findById(id).orElseThrow().getStatus().name());
    }

    @Test
    void expiredPendingReturnsSlotOnlyOnce() {
        open();
        Long promo = coupon("10", 1);
        Long id = create("expire-coupon").booking().id();
        terminate(id, true, false);
        terminate(id, true, false);
        assertEquals(0, used(promo));
        assertEquals("EXPIRED", bookings.findById(id).orElseThrow().getStatus().name());
    }

    @Test
    void freeBookingIsConfirmedAndCancellationDoesNotReturnConsumedCoupon() {
        open();
        Long promo = coupon("100", 1);
        var result = create("free-coupon");
        assertEquals(BigDecimal.ZERO, result.booking().totalPrice());
        assertEquals("CONFIRMED", result.booking().status());
        assertNull(result.booking().expiresAt());
        terminate(result.booking().id(), false, true);
        assertEquals(1, used(promo));
    }

    @Test
    void bookingInsertFailureRollsBackCouponAndInventory() {
        open();
        Long promo = coupon("10", 1);
        jdbc.execute(
                "CREATE TRIGGER promo_booking_failure BEFORE INSERT ON bookings FOR EACH ROW SIGNAL"
                        + " SQLSTATE '45000' SET MESSAGE_TEXT='isolated failure'");
        try {
            assertThrows(ResourceConflictException.class, () -> create("fail-coupon"));
        } finally {
            jdbc.execute("DROP TRIGGER IF EXISTS promo_booking_failure");
        }
        assertEquals(0, used(promo));
        assertEquals(0, bookings.count());
        assertEquals(
                12,
                jdbc.queryForObject(
                        "SELECT SUM(rooms_available) FROM room_availability", Integer.class));
        assertTrue(create("fail-coupon").created());
    }

    @Test
    void twoGuestsCompeteForLastSlotOnlyOneBookingCommits() throws Exception {
        open();
        Long promo = coupon("10", 1);
        User other = user("other-coupon@example.com", User.UserRole.GUEST);
        var start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var a =
                    pool.submit(
                            () -> {
                                start.await();
                                try {
                                    return create("last-slot-a").created();
                                } catch (ResourceConflictException ex) {
                                    return false;
                                }
                            });
            var b =
                    pool.submit(
                            () -> {
                                start.await();
                                var r =
                                        new CreateBookingRequest(
                                                property.getId(),
                                                room.getId(),
                                                rate.getId(),
                                                1,
                                                2,
                                                0,
                                                day,
                                                day.plusDays(3),
                                                "Guest",
                                                "guest@example.com",
                                                "0901234567",
                                                "SALE");
                                try {
                                    return as(other, () -> bookingService.create(r, "last-slot-b"))
                                            .created();
                                } catch (ResourceConflictException ex) {
                                    return false;
                                }
                            });
            start.countDown();
            assertEquals(
                    1,
                    (a.get(20, TimeUnit.SECONDS) ? 1 : 0) + (b.get(20, TimeUnit.SECONDS) ? 1 : 0));
        }
        assertEquals(1, used(promo));
        assertEquals(1, bookings.count());
        assertEquals(
                9,
                jdbc.queryForObject(
                        "SELECT SUM(rooms_available) FROM room_availability", Integer.class));
    }
    vn.staynest.feature.promotion.dto.PromotionRequest reviseCoupon(Integer limit,vn.staynest.feature.promotion.Promotion.Status status){return new vn.staynest.feature.promotion.dto.PromotionRequest("SALE",vn.staynest.feature.promotion.Promotion.Type.PERCENT,new BigDecimal("10"),null,day.minusDays(2),day.plusDays(2),limit,status);}
    User couponAdmin(){return users.findByEmail("coupon-admin@example.com").orElseThrow();}
    @Test void quoteReadsCurrentCouponWithoutReserving(){Long id=coupon("10",2);for(int i=0;i<2;i++){var quote=as(actor,()->promotions.quote(new vn.staynest.feature.promotion.dto.PromotionQuoteRequest(" sale ",new BigDecimal("1000"))));assertEquals(new BigDecimal("100"),quote.discountAmount());}assertEquals(0,used(id));}
    @Test void adminCanReviseListAndDeleteUnusedInactiveCoupon(){Long id=coupon("10",2);as(couponAdmin(),()->promotions.update(id,reviseCoupon(2,vn.staynest.feature.promotion.Promotion.Status.INACTIVE)));assertEquals("INACTIVE",as(couponAdmin(),()->promotions.detail(id)).status());assertEquals(1,as(couponAdmin(),()->promotions.list(0,10)).content().size());as(couponAdmin(),()->{promotions.delete(id);return true;});assertThrows(vn.staynest.exception.ResourceNotFoundException.class,()->as(couponAdmin(),()->promotions.detail(id)));}
    @Test void cancelledBookingStillProtectsCouponHistory(){open();Long id=coupon("10",2);Long bookingId=create("coupon-history").booking().id();terminate(bookingId,false,false);assertEquals(0,used(id));as(couponAdmin(),()->promotions.update(id,reviseCoupon(2,vn.staynest.feature.promotion.Promotion.Status.INACTIVE)));assertThrows(ResourceConflictException.class,()->as(couponAdmin(),()->{promotions.delete(id);return true;}));assertTrue(bookings.existsById(bookingId));}
    @Test void mysqlRejectsCounterBeyondLimit(){Long id=coupon("10",1);assertThrows(org.springframework.dao.DataAccessException.class,()->jdbc.update("UPDATE promotions SET used_count=2 WHERE id=?",id));assertEquals(0,used(id));}
    @Test void minimumSpendUsesServerTotalAndDoesNotReserveOnFailure(){open();Long id=coupon("10",2);var input=new vn.staynest.feature.promotion.dto.PromotionRequest("SALE",vn.staynest.feature.promotion.Promotion.Type.PERCENT,BigDecimal.TEN,null,day.minusDays(2),day.plusDays(2),2,vn.staynest.feature.promotion.Promotion.Status.ACTIVE,new BigDecimal("2000000"));as(couponAdmin(),()->promotions.update(id,input));assertThrows(ResourceConflictException.class,()->create("below-minimum"));assertEquals(0,bookings.count());assertEquals(0,used(id));assertEquals(12,jdbc.queryForObject("SELECT SUM(rooms_available) FROM room_availability",Integer.class));}
}
