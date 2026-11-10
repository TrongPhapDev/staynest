package vn.staynest.feature.booking;
import vn.staynest.feature.booking.dto.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import java.util.concurrent.*;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.*;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.staynest.feature.booking.dto.CreateBookingRequest;
import vn.staynest.feature.user.*;
import vn.staynest.feature.partneraccount.*;
import vn.staynest.feature.property.*;
import vn.staynest.feature.roomtype.*;
import vn.staynest.feature.rateplan.*;
import vn.staynest.feature.cancellationpolicy.*;
import vn.staynest.feature.availability.*;
import static org.junit.jupiter.api.Assertions.*;

@org.springframework.test.annotation.DirtiesContext(classMode = org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
@SpringBootTest(properties = { "spring.jpa.hibernate.ddl-auto=create-drop", "spring.jpa.show-sql=false",
        "spring.sql.init.mode=never", "app.seed-data=false", "spring.jpa.open-in-view=false",
        "app.booking.expiry.enabled=false", "app.payment.refund.enabled=false" })
@ActiveProfiles("booking-model-it")
@EnabledIfEnvironmentVariable(named = "STAYNEST_MYSQL_TEST_URL", matches = ".+")
class BookingModelMySqlIntegrationTest {
    @DynamicPropertySource
    static void isolated(DynamicPropertyRegistry registry) {
        String url = System.getenv("STAYNEST_MYSQL_TEST_URL");
        if (url == null || !url.matches("jdbc:mysql://127\\.0\\.0\\.1:[0-9]{4,5}/staynest_inventory_it(?:\\?.*)?")
                || url.startsWith("jdbc:mysql://127.0.0.1:3306/")) {
            throw new IllegalStateException("Refusing unsafe Booking test datasource");
        }
        registry.add("spring.datasource.url", () -> url);
        registry.add("spring.datasource.username", () -> "root");
        registry.add("spring.datasource.password",
                () -> java.util.Objects.toString(System.getenv("STAYNEST_MYSQL_TEST_PASSWORD"), ""));
    }

    @Autowired
    BookingRepository bookings;
    @Autowired
    BookingDetailRepository details;
    @Autowired
    BookingPolicySnapshotRepository snapshots;
    @Autowired
    RatePlanRepository rates;
    @Autowired
    RoomAvailabilityRepository inventory;
    @Autowired
    RoomTypeRepository rooms;
    @Autowired
    PropertyRepository properties;
    @Autowired
    PartnerRepository partners;
    @Autowired
    UserRepository users;
    @Autowired
    CancellationPolicyRepository policies;
    @Autowired
    BookingRequestValidator validator;
    @Autowired
    BookingDraftFactory factory;
    @Autowired
    EntityManager em;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    PlatformTransactionManager transactionManager;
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
        tx.executeWithoutResult(s -> {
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
        tx.executeWithoutResult(s -> {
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
        var command = validator.validate(
                new CreateBookingRequest(property.getId(), room.getId(), rate.getId(), 2, 4, 2, day, day.plusDays(3),
                        "Guest", "guest@example.com", "0901234567", null),
                key);
        return factory.create(user, property, room, rate, command, List.of(new BookingNightPrice(day, price),
                new BookingNightPrice(day.plusDays(1), price), new BookingNightPrice(day.plusDays(2), price)),
                Instant.now());
    }

    Long save(BookingDraft draft) {
        return tx.execute(s -> {
            bookings.saveAndFlush(draft.booking());
            details.saveAllAndFlush(draft.details());
            snapshots.saveAndFlush(draft.policySnapshot());
            return draft.booking().getId();
        });
    }

    @Test
    void persistsRootAllNightsAndOnePolicySnapshotWithoutTouchingInventory() {
        Long id = save(draft(actor, "model-key", new BigDecimal("450000")));
        var booking = bookings.findById(id).orElseThrow();
        assertEquals(new BigDecimal("2700000"), booking.getTotalPrice());
        assertEquals(Booking.BookingStatus.PENDING, booking.getStatus());
        assertNotNull(booking.getExpiresAt());
        var nights = details.findAllByBooking_IdOrderByStayDateAsc(id);
        assertEquals(3, nights.size());
        assertEquals(day, nights.getFirst().getStayDate());
        assertEquals(new BigDecimal("450000"), nights.getFirst().getPricePerNight());
        var snapshot = snapshots.findByBooking_Id(id).orElseThrow();
        assertEquals("Snapshot source", snapshot.getPolicyName());
        assertEquals(day.atTime(14, 0).atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toInstant().minusSeconds(86400),
                snapshot.getFreeCancelDeadlineAt());
        assertEquals(0, inventory.count(), "This tests model persistence only, not a reservation service");
        assertEquals(id, bookings.findByUser_IdAndIdempotencyKey(actor.getId(), "model-key").orElseThrow().getId());
    }

    @Test
    void zeroTotalPersistsConfirmedWithNullExpiry() {
        Long id = save(draft(actor, "free", BigDecimal.ZERO));
        var root = bookings.findById(id).orElseThrow();
        assertEquals(Booking.BookingStatus.CONFIRMED, root.getStatus());
        assertNull(root.getExpiresAt());
        assertEquals(BigDecimal.ZERO, root.getTotalPrice());
    }

    @Test
    void uniqueKeyIsScopedToUserAndCaseSensitiveInActualMysql() {
        save(draft(actor, "Key", BigDecimal.ONE));
        assertThrows(DataIntegrityViolationException.class, () -> save(draft(actor, "Key", BigDecimal.ONE)));
        save(draft(actor, "key", BigDecimal.ONE));
        var other = user("other@example.com", User.UserRole.GUEST);
        save(draft(other, "Key", BigDecimal.ONE));
        assertEquals(3, bookings.count());
        assertEquals(9, details.count());
        assertEquals(3, snapshots.count());
        assertNotEquals(bookings.findByUser_IdAndIdempotencyKey(actor.getId(), "Key").orElseThrow().getId(),
                bookings.findByUser_IdAndIdempotencyKey(actor.getId(), "key").orElseThrow().getId());
    }

    @Test
    void duplicateDetailAndSnapshotAreBlockedByMysqlUnique() {
        Long id = save(draft(actor, "unique", BigDecimal.ONE));
        assertThrows(DataIntegrityViolationException.class, () -> tx.executeWithoutResult(s -> {
            var root = em.getReference(Booking.class, id);
            details.saveAndFlush(
                    BookingDetail.snapshot(root, room, rate, 2, new BookingNightPrice(day, BigDecimal.ONE)));
        }));
        assertThrows(DataIntegrityViolationException.class, () -> tx.executeWithoutResult(s -> {
            snapshots.saveAndFlush(
                    BookingPolicySnapshot.snapshot(em.getReference(Booking.class, id), rate, Instant.now()));
        }));
        assertEquals(3, details.count());
        assertEquals(1, snapshots.count());
    }

    @Test
    void sourceCatalogAndActorDeletesAreRestrictedByRealFks() {
        save(draft(actor, "restrict", BigDecimal.ONE));
        for (Runnable delete : List.<Runnable>of(() -> {
            rates.deleteById(rate.getId());
            rates.flush();
        },
                () -> {
                    rooms.deleteById(room.getId());
                    rooms.flush();
                }, () -> {
                    properties.deleteById(property.getId());
                    properties.flush();
                },
                () -> {
                    policies.deleteById(policy.getId());
                    policies.flush();
                }, () -> {
                    users.deleteById(actor.getId());
                    users.flush();
                })) {
            assertThrows(DataIntegrityViolationException.class, () -> tx.executeWithoutResult(s -> delete.run()));
        }
        assertEquals(1, bookings.count());
        assertEquals(3, details.count());
    }

    @Test
    void catalogChangesDoNotRewritePersistedPriceAndPolicySnapshots() {
        Long id = save(draft(actor, "snapshot", new BigDecimal("450000")));
        tx.executeWithoutResult(s -> {
            em.find(RoomType.class, room.getId()).setBasePrice(new BigDecimal("900000"));
            em.find(RatePlan.class, rate.getId()).setRefundable(false);
            var source = em.find(CancellationPolicy.class, policy.getId());
            source.setName("Changed policy");
            source.setPenaltyPercent(BigDecimal.ZERO);
            source.setFreeCancelBeforeHours(0);
        });
        var snapshot = snapshots.findByBooking_Id(id).orElseThrow();
        assertEquals("Snapshot source", snapshot.getPolicyName());
        assertEquals(new BigDecimal("20.50"), snapshot.getPenaltyPercent());
        assertTrue(snapshot.isRefundable());
        assertEquals(24, snapshot.getFreeCancelBeforeHours());
        assertEquals(new BigDecimal("450000"),
                details.findAllByBooking_IdOrderByStayDateAsc(id).getFirst().getPricePerNight());
        assertEquals(new BigDecimal("2700000"), bookings.findById(id).orElseThrow().getTotalPrice());
    }

    @Test
    void immutableMappingsDoNotFlushAccidentalSnapshotFieldMutation() {
        Long id = save(draft(actor, "immutable", BigDecimal.TEN));
        tx.executeWithoutResult(s -> {
            var detail = details.findAllByBooking_IdOrderByStayDateAsc(id).getFirst();
            ReflectionTestUtils.setField(detail, "pricePerNight", BigDecimal.ONE);
            var snapshot = snapshots.findByBooking_Id(id).orElseThrow();
            ReflectionTestUtils.setField(snapshot, "policyName", "Attempted edit");
            em.flush();
        });
        assertEquals(BigDecimal.TEN, details.findAllByBooking_IdOrderByStayDateAsc(id).getFirst().getPricePerNight());
        assertEquals("Snapshot source", snapshots.findByBooking_Id(id).orElseThrow().getPolicyName());
    }

    @Test
    void checksEnforceMoneyDatePendingExpiryQuantityAndPercent() {
        Long id = save(draft(actor, "checks", BigDecimal.TEN));
        for (String sql : List.of("UPDATE bookings SET total_price=1 WHERE id=?",
                "UPDATE bookings SET check_out_date=check_in_date WHERE id=?",
                "UPDATE bookings SET expires_at=NULL WHERE id=?",
                "UPDATE booking_details SET quantity=0 WHERE booking_id=?",
                "UPDATE booking_policy_snapshots SET penalty_percent=101 WHERE booking_id=?")) {
            var failure = assertThrows(DataAccessException.class, () -> jdbc.update(sql, id));
            assertEquals(3819, ((java.sql.SQLException) failure.getMostSpecificCause()).getErrorCode());
        }
    }

    @Test
    void lateChildFailureRollsBackEarlierRootAndDetailInSameTransaction() {
        var draft = draft(actor, "rollback", BigDecimal.TEN);
        assertThrows(DataIntegrityViolationException.class, () -> tx.executeWithoutResult(s -> {
            bookings.saveAndFlush(draft.booking());
            details.saveAllAndFlush(draft.details());
            details.saveAndFlush(
                    BookingDetail.snapshot(draft.booking(), room, rate, 2, new BookingNightPrice(day, BigDecimal.ONE)));
        }));
        assertEquals(0, bookings.count());
        assertEquals(0, details.count());
        assertEquals(0, snapshots.count());
    }

    @Test
    void concurrentSameUserKeyHasOnePersistedAggregateWithoutReplayService() throws Exception {
        var ready = new CountDownLatch(2);
        var start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var results = new java.util.ArrayList<Future<Boolean>>();
            for (int i = 0; i < 2; i++) {
                results.add(pool.submit(() -> {
                    var draft = draft(actor, "same-key", BigDecimal.ONE);
                    ready.countDown();
                    assertTrue(start.await(10, TimeUnit.SECONDS));
                    try {
                        save(draft);
                        return true;
                    } catch (DataIntegrityViolationException expected) {
                        return false;
                    }
                }));
            }
            assertTrue(ready.await(10, TimeUnit.SECONDS));
            start.countDown();
            int wins = 0;
            for (var result : results) {
                if (result.get(20, TimeUnit.SECONDS)) {
                    wins++;
                }
            }
            assertEquals(1, wins);
        }
        assertEquals(1, bookings.count());
        assertEquals(3, details.count());
        assertEquals(1, snapshots.count());
    }

    @Test
    void schemaHasNamedFksUniqueAndCaseSensitiveKeyColumn() {
        assertEquals(9, jdbc.queryForObject(
                "SELECT COUNT(*) FROM information_schema.TABLE_CONSTRAINTS WHERE CONSTRAINT_SCHEMA=DATABASE() "
                        + "AND TABLE_NAME IN ('bookings','booking_details','booking_policy_snapshots') AND CONSTRAINT_TYPE='FOREIGN KEY'",
                Integer.class));
        assertEquals("ascii_bin", jdbc.queryForObject(
                "SELECT COLLATION_NAME FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='bookings' AND COLUMN_NAME='idempotency_key'",
                String.class));
        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM information_schema.TABLE_CONSTRAINTS WHERE CONSTRAINT_SCHEMA=DATABASE() AND CONSTRAINT_NAME='uk_bookings_user_key'",
                Integer.class));
        assertEquals(new BigDecimal("0"), new BigDecimal(jdbc.queryForObject(
                "SELECT COLUMN_DEFAULT FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='bookings' AND COLUMN_NAME='discount_amount'",
                String.class)));
    }
}
