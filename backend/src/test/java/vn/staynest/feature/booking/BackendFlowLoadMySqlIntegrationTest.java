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
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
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
class BackendFlowLoadMySqlIntegrationTest {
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

    @org.springframework.boot.test.web.server.LocalServerPort int port;
    @Autowired org.springframework.security.oauth2.jwt.JwtEncoder jwt;

    @Test
    void concurrentHttpBookingAndCancelPreserveCouponAndInventory() throws Exception {
        open();
        Long promo = coupon("10", 3);
        var claims =
                org.springframework.security.oauth2.jwt.JwtClaimsSet.builder()
                        .subject(actor.getEmail())
                        .claim("role", "GUEST")
                        .claim("userId", actor.getId())
                        .issuedAt(Instant.now())
                        .expiresAt(Instant.now().plusSeconds(600))
                        .build();
        var header =
                org.springframework.security.oauth2.jwt.JwsHeader.with(
                                org.springframework.security.oauth2.jose.jws.MacAlgorithm.HS256)
                        .build();
        String bearer =
                jwt.encode(
                                org.springframework.security.oauth2.jwt.JwtEncoderParameters.from(
                                        header, claims))
                        .getTokenValue();
        String payload =
                "{\"propertyId\":"
                        + property.getId()
                        + ",\"roomTypeId\":"
                        + room.getId()
                        + ",\"ratePlanId\":"
                        + rate.getId()
                        + ",\"quantity\":1,\"adults\":2,\"children\":0,\"checkInDate\":\""
                        + day
                        + "\",\"checkOutDate\":\""
                        + day.plusDays(3)
                        + "\",\"contactName\":\"Guest\",\"contactEmail\":\"guest@example.test\",\"contactPhone\":\"0901234567\",\"promotionCode\":\"SALE\"}";
        record Attempt(int status, long millis) {}
        var outcomes = new java.util.ArrayList<Attempt>();
        long started = System.nanoTime();
        try (var client =
                        java.net.http.HttpClient.newBuilder()
                                .connectTimeout(Duration.ofSeconds(5))
                                .build();
                var pool = Executors.newFixedThreadPool(12)) {
            var start = new CountDownLatch(1);
            var futures = new java.util.ArrayList<Future<Attempt>>();
            for (int i = 0; i < 20; i++) {
                final int index = i;
                futures.add(
                        pool.submit(
                                () -> {
                                    start.await();
                                    long before = System.nanoTime();
                                    var request =
                                            java.net.http.HttpRequest.newBuilder(
                                                            java.net.URI.create(
                                                                    "http://127.0.0.1:"
                                                                            + port
                                                                            + "/api/v1/guest/bookings"))
                                                    .timeout(Duration.ofSeconds(25))
                                                    .header("Authorization", "Bearer " + bearer)
                                                    .header("Content-Type", "application/json")
                                                    .header("Idempotency-Key", "load-" + index)
                                                    .POST(
                                                            java.net.http.HttpRequest.BodyPublishers
                                                                    .ofString(payload))
                                                    .build();
                                    var response =
                                            client.send(
                                                    request,
                                                    java.net.http.HttpResponse.BodyHandlers
                                                            .ofString());
                                    assertTrue(
                                            java.util.Set.of(201, 409)
                                                    .contains(response.statusCode()),
                                            "Unexpected HTTP "
                                                    + response.statusCode()
                                                    + ": "
                                                    + response.body());
                                    return new Attempt(
                                            response.statusCode(),
                                            TimeUnit.NANOSECONDS.toMillis(
                                                    System.nanoTime() - before));
                                }));
            }
            start.countDown();
            for (var future : futures) outcomes.add(future.get(30, TimeUnit.SECONDS));
            assertEquals(3, outcomes.stream().filter(a -> a.status() == 201).count());
            assertEquals(17, outcomes.stream().filter(a -> a.status() == 409).count());
            assertEquals(3, used(promo));
            assertEquals(3, bookings.count());
            assertEquals(
                    3,
                    jdbc.queryForObject(
                            "SELECT SUM(rooms_available) FROM room_availability", Integer.class));
            for (var booking : bookings.findAll()) {
                var cancel =
                        java.net.http.HttpRequest.newBuilder(
                                        java.net.URI.create(
                                                "http://127.0.0.1:"
                                                        + port
                                                        + "/api/v1/guest/bookings/"
                                                        + booking.getId()
                                                        + "/cancel"))
                                .timeout(Duration.ofSeconds(15))
                                .header("Authorization", "Bearer " + bearer)
                                .header("Content-Type", "application/json")
                                .POST(
                                        java.net.http.HttpRequest.BodyPublishers.ofString(
                                                "{\"reason\":\"load fixture cleanup\"}"))
                                .build();
                var response =
                        client.send(cancel, java.net.http.HttpResponse.BodyHandlers.ofString());
                assertEquals(200, response.statusCode(), response.body());
            }
        }
        assertEquals(0, used(promo));
        assertEquals(
                12,
                jdbc.queryForObject(
                        "SELECT SUM(rooms_available) FROM room_availability", Integer.class));
        var times = outcomes.stream().map(Attempt::millis).sorted().toList();
        var report =
                java.util.Map.of(
                        "scope",
                        "isolated MySQL8.0 native + embedded HTTP/JWT; local smoke only, not"
                            + " production capacity",
                        "requests",
                        20,
                        "concurrency",
                        12,
                        "created",
                        3,
                        "conflicts",
                        17,
                        "p95Millis",
                        times.get(18),
                        "maxMillis",
                        times.get(19),
                        "totalMillis",
                        TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started),
                        "afterCancelUsedCount",
                        used(promo));
        java.nio.file.Files.writeString(
                java.nio.file.Path.of("..", "target", "backend-completion-load.json"),
                tools.jackson.databind.json.JsonMapper.builder()
                        .build()
                        .writeValueAsString(report));
    }
}
