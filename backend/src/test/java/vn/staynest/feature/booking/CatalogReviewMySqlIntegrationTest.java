package vn.staynest.feature.booking;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import vn.staynest.exception.*;
import vn.staynest.feature.catalog.*;
import vn.staynest.feature.partneraccount.*;
import vn.staynest.feature.property.*;
import vn.staynest.feature.review.*;
import vn.staynest.feature.roomtype.*;
import vn.staynest.feature.user.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;

@org.springframework.test.annotation.DirtiesContext(classMode = org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
@SpringBootTest(
        properties = {
            "spring.jpa.hibernate.ddl-auto=create-drop",
            "spring.jpa.show-sql=false",
            "spring.sql.init.mode=never",
            "app.seed-data=false",
            "app.media.seed=false",
            "spring.jpa.open-in-view=false",
            "app.booking.expiry.enabled=false",
            "app.payment.refund.enabled=false"
        })
@EnabledIfEnvironmentVariable(named = "STAYNEST_MYSQL_TEST_URL", matches = ".+")
class CatalogReviewMySqlIntegrationTest {
    @DynamicPropertySource
    static void database(DynamicPropertyRegistry r) {
        String url = System.getenv("STAYNEST_MYSQL_TEST_URL");
        if (url == null
                || !url.matches(
                        "jdbc:mysql://127\\.0\\.0\\.1:[0-9]{4,5}/staynest_inventory_it(?:\\?.*)?")
                || url.contains(":3306/"))
            throw new IllegalStateException("Refusing non-isolated database");
        r.add("spring.datasource.url", () -> url);
        r.add("spring.datasource.username", () -> "root");
        r.add("spring.datasource.password", () -> System.getenv("STAYNEST_MYSQL_TEST_PASSWORD"));
    }

    @Autowired EntityManager em;
    @Autowired PlatformTransactionManager manager;
    @Autowired ReviewService service;
    @Autowired ReviewRepository reviews;
    @Autowired CatalogContentService content;
    @Autowired JdbcTemplate jdbc;
    @MockitoBean BookingReadAccess access;
    TransactionTemplate tx;
    User guest, owner;
    Property property;
    RoomType room;
    Booking booking;

    @BeforeEach
    void setup() {
        tx = new TransactionTemplate(manager);
        tx.executeWithoutResult(
                s -> {
                    guest = user(User.UserRole.GUEST);
                    owner = user(User.UserRole.PARTNER);
                    var partner = new Partner();
                    partner.setUserId(owner.getId());
                    partner.setCompanyName("Isolated partner");
                    partner.setStatus(Partner.PartnerStatus.ACTIVE);
                    em.persist(partner);
                    property = new Property();
                    property.setPartner(partner);
                    property.setName("Isolated property");
                    property.setCity("Hanoi");
                    property.setAddress("Fixture only");
                    property.setPropertyType(Property.PropertyType.HOTEL);
                    property.setStatus(Property.PropertyStatus.ACTIVE);
                    property.markPublished();
                    em.persist(property);
                    room = new RoomType();
                    room.setProperty(property);
                    room.setName("Isolated room");
                    room.setMaxAdults(2);
                    room.setMaxChildren(0);
                    room.setBasePrice(BigDecimal.ZERO);
                    room.setStatus(RoomType.RoomStatus.ACTIVE);
                    em.persist(room);
                    booking = new Booking();
                    var now = Instant.now();
                    var fields = new LinkedHashMap<String, Object>();
                    fields.put("user", guest);
                    fields.put("property", property);
                    fields.put("checkInDate", LocalDate.of(2026, 10, 1));
                    fields.put("checkOutDate", LocalDate.of(2026, 10, 2));
                    fields.put("checkInAt", now.minusSeconds(172800));
                    fields.put("checkOutAt", now.minusSeconds(86400));
                    fields.put("adults", 2);
                    fields.put("children", 0);
                    fields.put("contactName", "Fixture");
                    fields.put("contactEmail", guest.getEmail());
                    fields.put("contactPhone", "0900000000");
                    fields.put("originalPrice", BigDecimal.ZERO);
                    fields.put("discountAmount", BigDecimal.ZERO);
                    fields.put("totalPrice", BigDecimal.ZERO);
                    fields.put("currency", "VND");
                    fields.put("status", Booking.BookingStatus.COMPLETED);
                    fields.put("idempotencyKey", UUID.randomUUID().toString());
                    fields.put("requestHash", "a".repeat(64));
                    fields.put("createdAt", now);
                    fields.put("updatedAt", now);
                    fields.forEach((k, v) -> ReflectionTestUtils.setField(booking, k, v));
                    em.persist(booking);
                    em.flush();
                });
        when(access.actor(anyBoolean())).thenReturn(guest);
    }

    User user(User.UserRole role) {
        var u = new User();
        u.setFullName("Isolated " + role);
        u.setEmail(UUID.randomUUID() + "@example.test");
        u.setPasswordHash("fixture");
        u.setRole(role);
        u.setStatus(User.UserStatus.ACTIVE);
        em.persist(u);
        return u;
    }

    @Test
    void concurrentCreateLeavesExactlyOneReview() throws Exception {
        var start = new CountDownLatch(1);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var tasks = new ArrayList<Future<String>>();
            for (int i = 0; i < 2; i++)
                tasks.add(
                        executor.submit(
                                () -> {
                                    start.await();
                                    try {
                                        service.create(
                                                new ReviewService.Create(
                                                        booking.getId(), 4, "Good stay"));
                                        return "created";
                                    } catch (ResourceConflictException ex) {
                                        return "conflict";
                                    }
                                }));
            start.countDown();
            var outcomes = new ArrayList<String>();
            for (var f : tasks) outcomes.add(f.get(15, TimeUnit.SECONDS));
            assertEquals(1, Collections.frequency(outcomes, "created"));
            assertEquals(1, Collections.frequency(outcomes, "conflict"));
            assertEquals(
                    1,
                    jdbc.queryForObject(
                            "select count(*) from reviews where booking_id=?",
                            Integer.class,
                            booking.getId()));
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void publicSummaryFiltersAndReplyVersionArePersisted() {
        var item = service.create(new ReviewService.Create(booking.getId(), 4, "Good stay"));
        var summary = service.list(property.getId(), 0, 5, null, "NEWEST");
        assertEquals(1, summary.count());
        assertEquals(4.0, summary.average());
        assertEquals(
                0, service.list(property.getId(), 0, 5, 5, "NEWEST").reviews().content().size());
        when(access.actor(anyBoolean())).thenReturn(owner);
        var updated =
                service.reply(item.id(), new ReviewService.Reply("Thank you", item.version()));
        assertEquals("Thank you", updated.ownerResponse());
        assertThrows(
                ResourceConflictException.class,
                () ->
                        service.reply(
                                item.id(),
                                new ReviewService.Reply("Stale response", item.version())));
    }

    @Test
    void databaseRejectsDuplicateAndInvalidRating() {
        var item = service.create(new ReviewService.Create(booking.getId(), 5, "Good"));
        var invalid =
                assertThrows(
                        org.springframework.dao.DataAccessException.class,
                        () -> jdbc.update("update reviews set rating=6 where id=?", item.id()));
        assertTrue(invalid.getMostSpecificCause().getMessage().contains("Check constraint"));
        assertThrows(
                org.springframework.dao.DataIntegrityViolationException.class,
                () ->
                        jdbc.update(
                                "insert into reviews"
                                    + " (booking_id,property_id,rating,comment,created_at,version)"
                                    + " values (?,?,5,'duplicate',UTC_TIMESTAMP(),0)",
                                booking.getId(),
                                property.getId()));
    }

    @Test
    void unauthorizedAndUnknownAmenityLeaveContentUnchanged() {
        var input =
                new CatalogContentService.ContentInput(
                        List.of(), Set.of("UNKNOWN"), null, null, null, null);
        assertThrows(
                ResourceNotFoundException.class,
                () -> content.update(property.getId(), null, input));
        when(access.actor(anyBoolean())).thenReturn(owner);
        assertThrows(
                InvalidRequestException.class, () -> content.update(property.getId(), null, input));
        assertEquals(0, content.read(property.getId(), false).amenities().size());
    }

    @Test
    void invalidRoomRollsBackPropertyChanges() {
        when(access.actor(anyBoolean())).thenReturn(owner);
        assertThrows(
                ResourceNotFoundException.class,
                () ->
                        content.update(
                                property.getId(),
                                Long.MAX_VALUE,
                                new CatalogContentService.ContentInput(
                                        List.of(), Set.of(), null, null, null, null)));
        assertEquals(
                0,
                jdbc.queryForObject(
                        "select count(*) from room_images where room_type_id=?",
                        Integer.class,
                        room.getId()));
    }

    @Test
    void lateDatabaseFailureRestoresDeletedGalleryRows() {
        tx.executeWithoutResult(
                s -> {
                    var asset =
                            new MediaAsset(
                                    "isolated/" + UUID.randomUUID(),
                                    "image/webp",
                                    10,
                                    false,
                                    owner.getId());
                    em.persist(asset);
                    em.persist(new RoomImage(room, asset, "Existing photo", 0));
                    em.flush();
                });
        when(access.actor(anyBoolean())).thenReturn(owner);
        var input =
                new CatalogContentService.ContentInput(
                        List.of(), Set.of(), new BigDecimal("25"), "x".repeat(100), 1, "Garden");
        assertThrows(
                org.springframework.dao.DataIntegrityViolationException.class,
                () -> content.update(property.getId(), room.getId(), input));
        assertEquals(
                1,
                jdbc.queryForObject(
                        "select count(*) from room_images where room_type_id=?",
                        Integer.class,
                        room.getId()));
    }

    @AfterEach
    void clearSecurity() {
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
    }

    @Test
    void privateUploadIsVisibleOnlyToItsUploader() {
        Long id =
                tx.execute(
                        s -> {
                            var asset =
                                    new MediaAsset(
                                            "private/" + UUID.randomUUID(),
                                            "image/webp",
                                            10,
                                            false,
                                            owner.getId());
                            em.persist(asset);
                            em.flush();
                            return asset.getId();
                        });
        assertThrows(ResourceNotFoundException.class, () -> content.visibleAsset(id));
        var authentication =
                org.springframework.security.authentication.UsernamePasswordAuthenticationToken
                        .authenticated(
                                "fixture",
                                "test",
                                List.of(
                                        new org.springframework.security.core.authority
                                                .SimpleGrantedAuthority("ROLE_PARTNER")));
        org.springframework.security.core.context.SecurityContextHolder.getContext()
                .setAuthentication(authentication);
        when(access.actor(false)).thenReturn(owner);
        assertEquals(id, content.visibleAsset(id).getId());
        when(access.actor(false)).thenReturn(guest);
        assertThrows(ResourceNotFoundException.class, () -> content.visibleAsset(id));
    }

    @Test
    void deletingUnusedRoomRemovesGalleryLinksButKeepsSharedAsset() {
        Long assetId =
                tx.execute(
                        s -> {
                            var asset =
                                    new MediaAsset(
                                            "delete-test/" + UUID.randomUUID(),
                                            "image/webp",
                                            10,
                                            false,
                                            owner.getId());
                            em.persist(asset);
                            em.persist(new RoomImage(room, asset, "Room photo", 0));
                            em.flush();
                            return asset.getId();
                        });
        tx.executeWithoutResult(s -> em.remove(em.find(RoomType.class, room.getId())));
        assertEquals(
                0,
                jdbc.queryForObject(
                        "select count(*) from room_images where room_type_id=?",
                        Integer.class,
                        room.getId()));
        assertEquals(
                1,
                jdbc.queryForObject(
                        "select count(*) from media_assets where id=?", Integer.class, assetId));
    }

    @Test
    void foreignKeysRejectMissingAsset() {
        assertThrows(
                org.springframework.dao.DataIntegrityViolationException.class,
                () ->
                        jdbc.update(
                                "insert into"
                                    + " property_images(property_id,asset_id,caption,display_order)"
                                    + " values (?,999999,'missing',0)",
                                property.getId()));
    }
}
