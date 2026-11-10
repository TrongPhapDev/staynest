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
            "app.mail.enabled=true",
            "app.mail.from=staynest@example.test",
            "spring.jpa.open-in-view=false",
            "app.booking.expiry.enabled=false",
            "app.payment.refund.enabled=false"
        })
@ActiveProfiles("promotion-booking-it")
@EnabledIfEnvironmentVariable(named = "STAYNEST_MYSQL_TEST_URL", matches = ".+")
class BookingMailMySqlIntegrationTest {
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

    @org.springframework.test.context.bean.override.mockito.MockitoBean
    org.springframework.mail.javamail.JavaMailSender sender;

    @org.junit.jupiter.api.BeforeEach
    void configureSender() {
        org.mockito.Mockito.reset(sender);
        org.mockito.Mockito.doAnswer(
                        call -> {
                            assertFalse(
                                    org.springframework.transaction.support
                                            .TransactionSynchronizationManager
                                            .isActualTransactionActive(),
                                    "SMTP must run after read transaction closes");
                            return null;
                        })
                .when(sender)
                .send(
                        org.mockito.ArgumentMatchers.any(
                                org.springframework.mail.SimpleMailMessage.class));
    }

    @Test
    void committedFreeBookingSendsOnceAndReplayDoesNotSendAgain() {
        open();
        coupon("100", 2);
        var first = create("mail-free");
        var message =
                org.mockito.ArgumentCaptor.forClass(
                        org.springframework.mail.SimpleMailMessage.class);
        org.mockito.Mockito.verify(sender, org.mockito.Mockito.timeout(5000))
                .send(message.capture());
        assertEquals("guest@example.com", message.getValue().getTo()[0]);
        assertTrue(message.getValue().getText().contains("#" + first.booking().id()));
        create("mail-free");
        org.mockito.Mockito.verify(sender, org.mockito.Mockito.after(300).times(1))
                .send(
                        org.mockito.ArgumentMatchers.any(
                                org.springframework.mail.SimpleMailMessage.class));
    }

    @Test
    void rolledBackBookingDoesNotSendConfirmation() {
        open();
        coupon("100", 1);
        jdbc.execute(
                "CREATE TRIGGER promo_booking_failure BEFORE INSERT ON bookings FOR EACH ROW SIGNAL"
                        + " SQLSTATE '45000' SET MESSAGE_TEXT='isolated mail rollback'");
        try {
            assertThrows(ResourceConflictException.class, () -> create("mail-rollback"));
        } finally {
            jdbc.execute("DROP TRIGGER IF EXISTS promo_booking_failure");
        }
        org.mockito.Mockito.verify(sender, org.mockito.Mockito.after(300).never())
                .send(
                        org.mockito.ArgumentMatchers.any(
                                org.springframework.mail.SimpleMailMessage.class));
    }

    @Test
    void smtpFailureDoesNotUndoConfirmedBooking() {
        open();
        coupon("100", 1);
        org.mockito.Mockito.doThrow(
                        new org.springframework.mail.MailSendException("isolated SMTP failure"))
                .when(sender)
                .send(
                        org.mockito.ArgumentMatchers.any(
                                org.springframework.mail.SimpleMailMessage.class));
        var result = create("mail-failure");
        org.mockito.Mockito.verify(sender, org.mockito.Mockito.timeout(5000))
                .send(
                        org.mockito.ArgumentMatchers.any(
                                org.springframework.mail.SimpleMailMessage.class));
        assertEquals(
                Booking.BookingStatus.CONFIRMED,
                bookings.findById(result.booking().id()).orElseThrow().getStatus());
    }
}
