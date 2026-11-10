package vn.staynest.feature.availability;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.*;
import java.util.function.Supplier;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.staynest.exception.ResourceConflictException;
import vn.staynest.feature.availability.dto.*;
import vn.staynest.feature.partneraccount.*;
import vn.staynest.feature.property.*;
import vn.staynest.feature.roomtype.*;
import vn.staynest.feature.user.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

   
                                                                        
            
   
@org.springframework.test.annotation.DirtiesContext(classMode = org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
@SpringBootTest(properties = { "spring.jpa.hibernate.ddl-auto=create-drop", "spring.jpa.show-sql=false",
        "spring.sql.init.mode=never", "app.seed-data=false", "app.booking.expiry.enabled=false" })
@AutoConfigureMockMvc
@ActiveProfiles("inventory-it")
@EnabledIfEnvironmentVariable(named = "STAYNEST_MYSQL_TEST_URL", matches = ".+")
class AvailabilityMySqlIntegrationTest {
    @DynamicPropertySource
    static void isolatedDatabase(DynamicPropertyRegistry registry) {
        String url = System.getenv("STAYNEST_MYSQL_TEST_URL");
        if (url == null || !url.matches("jdbc:mysql://127\\.0\\.0\\.1:[0-9]{4,5}/staynest_inventory_it(?:\\?.*)?")
                || url.startsWith("jdbc:mysql://127.0.0.1:3306/")) {
            throw new IllegalStateException("Use the isolated Docker runner; refusing unsafe create-drop URL");
        }
        registry.add("spring.datasource.url", () -> url);
        registry.add("spring.datasource.username", () -> "root");
        registry.add("spring.datasource.password",
                () -> java.util.Objects.toString(System.getenv("STAYNEST_MYSQL_TEST_PASSWORD"), ""));
    }

    @Autowired
    AvailabilityService service;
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
    EntityManager em;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    MockMvc mvc;
    @Autowired
    PlatformTransactionManager transactionManager;
    TransactionTemplate tx;
    Long roomId;
    LocalDate day;
    static final String OWNER = "inventory-owner@example.com";

    @BeforeEach
    void seedCommittedFixtures() {
        tx = new TransactionTemplate(transactionManager);
        jdbc.execute("DROP TRIGGER IF EXISTS inventory_test_failure");
        tx.executeWithoutResult(s -> {
            inventory.deleteAllInBatch();
            rooms.deleteAllInBatch();
            properties.deleteAllInBatch();
            partners.deleteAllInBatch();
            users.deleteAllInBatch();
            User owner = user(OWNER, User.UserRole.PARTNER);
            user("other@example.com", User.UserRole.PARTNER);
            user("guest@example.com", User.UserRole.GUEST);
            Partner partner = new Partner();
            partner.setUserId(owner.getId());
            partner.setCompanyName("Integration fixture");
            partner.setStatus(Partner.PartnerStatus.ACTIVE);
            partners.saveAndFlush(partner);
            Property property = new Property();
            property.setPartner(partner);
            property.setName("Test property");
            property.setPropertyType(Property.PropertyType.HOMESTAY);
            property.setCity("Da Nang");
            property.setAddress("Fixture");
            property.setStatus(Property.PropertyStatus.ACTIVE);
            property.markPublished();
            properties.saveAndFlush(property);
            RoomType room = new RoomType();
            room.setProperty(property);
            room.setName("Test room");
            room.setMaxAdults(2);
            room.setMaxChildren(0);
            room.setBasePrice(new BigDecimal("500000"));
            room.setStatus(RoomType.RoomStatus.ACTIVE);
            roomId = rooms.saveAndFlush(room).getId();
        });
        day = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(1);
    }

    User user(String email, User.UserRole role) {
        User user = new User();
        user.setEmail(email);
        user.setFullName("Fixture");
        user.setPasswordHash("test-only");
        user.setRole(role);
        user.setStatus(User.UserStatus.ACTIVE);
        return users.saveAndFlush(user);
    }

    static UsernamePasswordAuthenticationToken auth(String email, String role) {
        return UsernamePasswordAuthenticationToken.authenticated(email, "test-only",
                List.of(new SimpleGrantedAuthority("ROLE_" + role)));
    }

    <T> T asOwner(Supplier<T> work) {
        SecurityContextHolder.getContext().setAuthentication(auth(OWNER, "PARTNER"));
        try {
            return work.get();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    AvailabilityResponse write(LocalDate date, int total, Long version) {
        return asOwner(() -> service.upsert(new UpsertAvailabilityRequest(roomId, date, total, null, version)));
    }

    RoomAvailability row(LocalDate date) {
        return inventory.findAllByRoomType_IdAndStayDateGreaterThanEqualAndStayDateLessThanOrderByStayDateAsc(
                roomId, date, date.plusDays(1)).getFirst();
    }

    String form(LocalDate date, int total, Long version) {
        return "{\"roomTypeId\":" + roomId + ",\"stayDate\":\"" + date + "\",\"totalRooms\":" + total
                + ",\"expectedVersion\":" + version + "}";
    }

    @Test
    void httpWritesRealRowsAndRejectsStaleVersions() throws Exception {
        mvc.perform(post("/api/v1/partner/availability").with(authentication(auth(OWNER, "PARTNER")))
                .contentType(MediaType.APPLICATION_JSON).content(form(day, 5, null)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.roomsAvailable").value(5));
        Long initial = row(day).getVersion();
        assertNotNull(initial);
        mvc.perform(post("/api/v1/partner/availability").with(authentication(auth(OWNER, "PARTNER")))
                .contentType(MediaType.APPLICATION_JSON).content(form(day, 8, initial))).andExpect(status().isOk());
        assertEquals(initial + 1, row(day).getVersion());
        for (Long version : new Long[] { initial, null }) {
            mvc.perform(post("/api/v1/partner/availability").with(authentication(auth(OWNER, "PARTNER")))
                    .contentType(MediaType.APPLICATION_JSON).content(form(day, 99, version)))
                    .andExpect(status().isConflict());
        }
        assertEquals(8, row(day).getTotalRooms());
    }

    @Test
    void httpOwnerRoleDateRangeAndServerFields() throws Exception {
        var request = post("/api/v1/partner/availability").contentType(MediaType.APPLICATION_JSON).content(form(day, 5, null));
        mvc.perform(request).andExpect(status().isUnauthorized());
        mvc.perform(request.with(authentication(auth("guest@example.com", "GUEST")))).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/partner/availability").with(authentication(auth("other@example.com", "PARTNER")))
                .contentType(MediaType.APPLICATION_JSON).content(form(day, 5, null))).andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/partner/availability").with(authentication(auth(OWNER, "PARTNER")))
                .contentType(MediaType.APPLICATION_JSON).content(form(day.minusDays(2), 5, null)))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/partner/availability").with(authentication(auth(OWNER, "PARTNER")))
                .contentType(MediaType.APPLICATION_JSON)
                .content(form(day, 5, null).replace("}", ",\"roomsAvailable\":999}")))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/partner/availability/mine").with(authentication(auth(OWNER, "PARTNER")))
                .param("roomTypeId", roomId.toString()).param("from", day.toString())
                .param("to", day.plusDays(91).toString()))
                .andExpect(status().isBadRequest());
        assertEquals(0, inventory.count());
    }

    @Test
    void mysqlEnforcesUniqueForeignKeyAndChecks() {
        write(day, 5, null);
        assertThrows(DataIntegrityViolationException.class, () -> tx.executeWithoutResult(s -> {
            RoomAvailability duplicate = new RoomAvailability();
            duplicate.setRoomType(em.getReference(RoomType.class, roomId));
            duplicate.setStayDate(day);
            duplicate.reviseCapacity(4, null);
            inventory.saveAndFlush(duplicate);
        }));
        assertThrows(DataIntegrityViolationException.class, () -> tx.executeWithoutResult(s -> {
            RoomAvailability orphan = new RoomAvailability();
            orphan.setRoomType(em.getReference(RoomType.class, Long.MAX_VALUE));
            orphan.setStayDate(day.plusDays(1));
            orphan.reviseCapacity(1, null);
            inventory.saveAndFlush(orphan);
        }));
        for (String invalid : List.of("total_rooms=-1", "rooms_available=-1", "rooms_available=6",
                "price_override=-1")) {
                                                                                          
                      
            var failure = assertThrows(org.springframework.dao.DataAccessException.class,
                    () -> jdbc.update("UPDATE room_availability SET " + invalid + " WHERE room_type_id=?", roomId));
            assertEquals(3819, ((java.sql.SQLException) failure.getMostSpecificCause()).getErrorCode());
        }
        assertThrows(DataIntegrityViolationException.class, () -> tx.executeWithoutResult(s -> {
            rooms.deleteById(roomId);
            rooms.flush();
        }));
        assertEquals(1, inventory.count());
        assertEquals(5, row(day).getRoomsAvailable());
    }

    @Test
    void reservedFixtureIsPreservedAndCapacityBelowReservedRejected() {
        var first = write(day, 10, null);
        jdbc.update("UPDATE room_availability SET rooms_available=7 WHERE id=?", first.id());               
                                                                                                             
        var next = write(day, 6, first.version());
        assertEquals(3, next.reservedRooms());
        assertEquals(3, next.roomsAvailable());
        assertThrows(ResourceConflictException.class, () -> write(day, 2, next.version()));
        assertEquals(6, row(day).getTotalRooms());
        assertEquals(3, row(day).getRoomsAvailable());
    }

    @Test
    void lateStaleBulkLeavesEveryDayUnchanged() {
        var a = write(day, 5, null);
        var b = write(day.plusDays(2), 6, null);
        assertThrows(ResourceConflictException.class,
                () -> asOwner(() -> service.bulk(new BulkAvailabilityRequest(roomId, List.of(
                        new BulkAvailabilityRequest.Item(day, 99, null, a.version()),
                        new BulkAvailabilityRequest.Item(day.plusDays(1), 9, null, null),
                        new BulkAvailabilityRequest.Item(day.plusDays(2), 99, null, b.version() + 1))))));
        assertEquals(2, inventory.count());
        assertEquals(5, row(day).getTotalRooms());
        assertEquals(a.version(), row(day).getVersion());
        assertEquals(6, row(day.plusDays(2)).getTotalRooms());
    }

    @Test
    void mysqlFailureAfterEarlierInsertRollsBackWholeBulk() {
                                                                                      
                                                    
        jdbc.execute("CREATE TRIGGER inventory_test_failure BEFORE INSERT ON room_availability FOR EACH ROW "
                + "BEGIN IF NEW.stay_date='" + day.plusDays(1)
                + "' THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='injected inventory failure'; END IF; END");
        try {
            var failure = assertThrows(RuntimeException.class,
                    () -> asOwner(() -> service.bulk(new BulkAvailabilityRequest(roomId, List.of(
                            new BulkAvailabilityRequest.Item(day, 5, null, null),
                            new BulkAvailabilityRequest.Item(day.plusDays(1), 6, null, null))))));
            Throwable cause = failure;
            while (cause.getCause() != null) {
                cause = cause.getCause();
            }
            assertTrue(cause.getMessage().contains("injected inventory failure"),
                    "Must reach the intended later MySQL write");
            assertEquals(0, inventory.count(), "Earlier IDENTITY insert must be undone by real DB rollback");
        } finally {
            jdbc.execute("DROP TRIGGER IF EXISTS inventory_test_failure");
        }
    }

    @Test
    void concurrentFirstCreationHasExactlyOneWinner() throws Exception {
        assertOneWinner(null);
        assertEquals(1, inventory.count());
    }

    @Test
    void concurrentSameVersionUpdatesHaveExactlyOneWinner() throws Exception {
        Long version = write(day, 5, null).version();
        assertOneWinner(version);
        assertEquals(version + 1, row(day).getVersion());
        assertEquals(1, inventory.count());
    }

    void assertOneWinner(Long version) throws Exception {
        try (var pool = Executors.newFixedThreadPool(2)) {
            var ready = new CountDownLatch(2);
            var start = new CountDownLatch(1);
            var results = new java.util.ArrayList<Future<Boolean>>();
            for (int total : List.of(7, 9)) {
                results.add(pool.submit(() -> {
                    ready.countDown();
                    if (!start.await(10, TimeUnit.SECONDS)) {
                        throw new AssertionError("Start timed out");
                    }
                    try {
                        write(day, total, version);
                        return true;
                    } catch (ResourceConflictException expected) {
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
            assertTrue(List.of(7, 9).contains(row(day).getTotalRooms()));
        }
    }

    @Test
    void inventoryWriteWaitsForActualMysqlRowLock() throws Exception {
        var first = write(day, 5, null);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var locked = new CountDownLatch(1);
            var release = new CountDownLatch(1);
            var started = new CountDownLatch(1);
            Future<?> holder = pool.submit(() -> tx.executeWithoutResult(s -> {
                inventory.findLockedByRoomType_IdAndStayDate(roomId, day).orElseThrow();
                locked.countDown();
                try {
                    if (!release.await(10, TimeUnit.SECONDS)) {
                        throw new AssertionError("Release timed out");
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException(e);
                }
            }));
            try {
                assertTrue(locked.await(10, TimeUnit.SECONDS));
                Future<?> writer = pool.submit(() -> {
                    started.countDown();
                    return write(day, 8, first.version());
                });
                assertTrue(started.await(5, TimeUnit.SECONDS));
                                                                                               
                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
                boolean waiting = false;
                while (System.nanoTime() < deadline) {
                    if (jdbc.queryForObject("SELECT COUNT(*) FROM performance_schema.data_lock_waits",
                            Long.class) > 0) {
                        waiting = true;
                        break;
                    }
                    Thread.sleep(50);
                }
                assertTrue(waiting, "MySQL must report a blocked transaction");
                assertFalse(writer.isDone());
                release.countDown();
                holder.get(10, TimeUnit.SECONDS);
                writer.get(10, TimeUnit.SECONDS);
                assertEquals(8, row(day).getTotalRooms());
            } finally {
                release.countDown();
            }
        }
    }

    @Test
    void bulkPublicCalendarUsesRealQueriesAndPriceFallback() throws Exception {
        asOwner(() -> service.bulk(new BulkAvailabilityRequest(roomId, List.of(
                new BulkAvailabilityRequest.Item(day.plusDays(2), 0, null, null),
                new BulkAvailabilityRequest.Item(day, 4, BigDecimal.ZERO, null)))));
        mvc.perform(get("/api/v1/public/availability").param("roomTypeId", roomId.toString())
                .param("from", day.toString()).param("to", day.plusDays(3).toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].stayDate").value(day.toString()))
                .andExpect(jsonPath("$.data[0].effectiveBasePrice").value(0))
                .andExpect(jsonPath("$.data[1].effectiveBasePrice").value(500000))
                .andExpect(jsonPath("$.data[1].roomsAvailable").value(0))
                .andExpect(jsonPath("$.data[0].version").doesNotExist());
        tx.executeWithoutResult(s -> {
            var room = rooms.findById(roomId).orElseThrow();
            room.setStatus(RoomType.RoomStatus.INACTIVE);
        });
        mvc.perform(get("/api/v1/public/availability").param("roomTypeId", roomId.toString())
                .param("from", day.toString()).param("to", day.plusDays(3).toString()))
                .andExpect(status().isNotFound());
    }

    @Test
    void publicCalendarHidesInactivePropertyAndSuspendedPartner() throws Exception {
        write(day, 4, null);
        for (String parent : List.of("property", "partner")) {
            tx.executeWithoutResult(s -> {
                var property = rooms.findById(roomId).orElseThrow().getProperty();
                property.setStatus(
                        parent.equals("property") ? Property.PropertyStatus.INACTIVE : Property.PropertyStatus.ACTIVE);
                property.getPartner().setStatus(
                        parent.equals("partner") ? Partner.PartnerStatus.SUSPENDED : Partner.PartnerStatus.ACTIVE);
            });
            mvc.perform(get("/api/v1/public/availability").param("roomTypeId", roomId.toString())
                    .param("from", day.toString()).param("to", day.plusDays(1).toString()))
                    .andExpect(status().isNotFound());
        }
    }

    @Test
    void httpBulkSortedAndNullOverrideClearsPrice() throws Exception {
        String body = "{\"roomTypeId\":" + roomId + ",\"items\":[{\"stayDate\":\"" + day.plusDays(1)
                + "\",\"totalRooms\":2},{\"stayDate\":\"" + day + "\",\"totalRooms\":4,\"priceOverride\":0}]}";
        mvc.perform(put("/api/v1/partner/availability/bulk").with(authentication(auth(OWNER, "PARTNER")))
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].stayDate").value(day.toString()));
        assertEquals(2, inventory.count());
        assertEquals(0, row(day).getPriceOverride().signum());
        write(day, 4, row(day).getVersion());
        assertNull(row(day).getPriceOverride());
        mvc.perform(get("/api/v1/partner/availability/mine").with(authentication(auth(OWNER, "PARTNER")))
                .param("roomTypeId", roomId.toString()).param("from", day.toString())
                .param("to", day.plusDays(1).toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.length()").value(1));
    }

    @Test
    void generatedSchemaHasNamedUniqueForeignKeyAndNotNullVersion() {
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM information_schema.TABLE_CONSTRAINTS WHERE "
                + "CONSTRAINT_SCHEMA=DATABASE() AND TABLE_NAME='room_availability' AND CONSTRAINT_NAME='uk_availability_room_date' AND CONSTRAINT_TYPE='UNIQUE'",
                Integer.class));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM information_schema.KEY_COLUMN_USAGE WHERE "
                + "CONSTRAINT_SCHEMA=DATABASE() AND TABLE_NAME='room_availability' AND CONSTRAINT_NAME='fk_availability_room_type' "
                + "AND COLUMN_NAME='room_type_id' AND REFERENCED_TABLE_NAME='room_types' AND REFERENCED_COLUMN_NAME='id'",
                Integer.class));
        assertEquals("NO", jdbc.queryForObject("SELECT IS_NULLABLE FROM information_schema.COLUMNS WHERE "
                + "TABLE_SCHEMA=DATABASE() AND TABLE_NAME='room_availability' AND COLUMN_NAME='version'",
                String.class));
    }
}
