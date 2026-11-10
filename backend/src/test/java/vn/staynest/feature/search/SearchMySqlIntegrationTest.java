package vn.staynest.feature.search;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import jakarta.persistence.EntityManager;

import org.hibernate.SessionFactory;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import vn.staynest.feature.availability.*;
import vn.staynest.feature.cancellationpolicy.*;
import vn.staynest.feature.partneraccount.*;
import vn.staynest.feature.property.*;
import vn.staynest.feature.rateplan.*;
import vn.staynest.feature.roomtype.*;
import vn.staynest.feature.search.dto.*;
import vn.staynest.feature.user.*;

import java.math.BigDecimal;
import java.nio.file.*;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.*;
import java.util.function.Consumer;

@org.springframework.test.annotation.DirtiesContext(classMode = org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
@SpringBootTest(
        properties = {
            "spring.jpa.hibernate.ddl-auto=create-drop",
            "spring.jpa.show-sql=false",
            "spring.sql.init.mode=never",
            "app.seed-data=false",
            "spring.jpa.open-in-view=false",
            "app.booking.expiry.enabled=false",
            "spring.jpa.properties.hibernate.generate_statistics=true",
            "logging.level.org.hibernate.stat=OFF"
        })
@AutoConfigureMockMvc
@ActiveProfiles("search-it")
@org.springframework.context.annotation.Import(SearchSqlCapture.class)
@EnabledIfEnvironmentVariable(named = "STAYNEST_MYSQL_TEST_URL", matches = ".+")
class SearchMySqlIntegrationTest {
    @DynamicPropertySource
    static void isolated(DynamicPropertyRegistry registry) {
        String url = System.getenv("STAYNEST_MYSQL_TEST_URL");
        if (url == null
                || !url.matches(
                        "jdbc:mysql://127\\.0\\.0\\.1:[0-9]{4,5}/staynest_inventory_it(?:\\?.*)?")
                || url.startsWith("jdbc:mysql://127.0.0.1:3306/")) {
            throw new IllegalStateException("Refusing non-isolated Search test datasource");
        }
        registry.add("spring.datasource.url", () -> url);
        registry.add("spring.datasource.username", () -> "root");
        registry.add(
                "spring.datasource.password",
                () ->
                        java.util.Objects.toString(
                                System.getenv("STAYNEST_MYSQL_TEST_PASSWORD"), ""));
    }

    @Autowired EntityManager em;
    @Autowired PlatformTransactionManager transactionManager;
    @Autowired PropertySearchService service;
    private final SearchStayCalculator calculator = new SearchStayCalculator();
    @Autowired SearchRequestValidator validator;
    @Autowired RatePlanRepository rates;
    @Autowired CancellationPolicyRepository policies;
    @Autowired RoomAvailabilityRepository stockRepository;
    @Autowired RoomTypeRepository rooms;
    @Autowired PropertyRepository properties;
    @Autowired PartnerRepository partners;
    @Autowired UserRepository users;
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    TransactionTemplate tx;
    LocalDate day;
    CancellationPolicy policy;
    Property property;
    RoomType room;
    RatePlan rate;
    int sequence;

    @BeforeEach
    void fixtures() {
        tx = new TransactionTemplate(transactionManager);
        tx.executeWithoutResult(
                s -> {
                    em.createQuery("delete from Review").executeUpdate();
                    em.createQuery("delete from Booking").executeUpdate();
                    rates.deleteAllInBatch();
                    stockRepository.deleteAllInBatch();
                    rooms.deleteAllInBatch();
                    properties.deleteAllInBatch();
                    partners.deleteAllInBatch();
                    policies.deleteAllInBatch();
                    users.deleteAllInBatch();
                });
        day = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(1);
        policy = new CancellationPolicy();
        policy.setName("Fixture policy");
        policy.setStatus(CancellationPolicy.PolicyStatus.ACTIVE);
        policy.setFreeCancelBeforeHours(24);
        policy.setPenaltyPercent(BigDecimal.TEN);
        persist(policy);
        property = property("Hanoi", Property.PropertyType.HOTEL, (byte) 4);
        room = room(property, "500000", 2, 1);
        rate = rate(room, "0");
    }

    <T> T persist(T entity) {
        tx.executeWithoutResult(
                s -> {
                    em.persist(entity);
                    em.flush();
                });
        return entity;
    }

    <T> void change(Class<T> type, Long id, Consumer<T> change) {
        tx.executeWithoutResult(s -> change.accept(em.find(type, id)));
    }

    Property property(String city, Property.PropertyType type, byte stars) {
        var user = new User();
        user.setEmail("search-" + (sequence++) + "@example.com");
        user.setFullName("Fixture");
        user.setPasswordHash("test-only");
        user.setRole(User.UserRole.PARTNER);
        persist(user);
        var partner = new Partner();
        partner.setUserId(user.getId());
        partner.setCompanyName("Fixture");
        partner.setStatus(Partner.PartnerStatus.ACTIVE);
        persist(partner);
        var p = new Property();
        p.setPartner(partner);
        p.setName("Fixture property " + sequence);
        p.setCity(city);
        p.setAddress("Test address");
        p.setPropertyType(type);
        p.setStarRating(stars);
        p.setStatus(Property.PropertyStatus.ACTIVE);
        p.markPublished();
        return persist(p);
    }

    RoomType room(Property parent, String price, int adults, int children) {
        var r = new RoomType();
        r.setProperty(parent);
        r.setName("Fixture room");
        r.setBasePrice(new BigDecimal(price));
        r.setMaxAdults(adults);
        r.setMaxChildren(children);
        r.setStatus(RoomType.RoomStatus.ACTIVE);
        return persist(r);
    }

    RatePlan rate(RoomType parent, String modifier) {
        var r = new RatePlan();
        r.setRoomType(parent);
        r.setCancellationPolicy(policy);
        r.setName("Fixture rate");
        r.setStatus(RatePlan.RateStatus.ACTIVE);
        r.setPriceModifierPercent(new BigDecimal(modifier));
        return persist(r);
    }

    RoomAvailability stock(RoomType parent, int offset, int available, String override) {
        var row = new RoomAvailability();
        row.setRoomType(parent);
        row.setStayDate(day.plusDays(offset));
        row.reviseCapacity(available, override == null ? null : new BigDecimal(override));
        return persist(row);
    }

    void full(RoomType parent, int nights, int available) {
        for (int i = 0; i < nights; i++) {
            stock(parent, i, available, null);
        }
    }

    PropertySearchRequest request(
            int nights,
            int quantity,
            int adults,
            int children,
            BigDecimal min,
            BigDecimal max,
            int page,
            int size) {
        return new PropertySearchRequest(
                "Hanoi",
                day,
                day.plusDays(nights),
                adults,
                children,
                quantity,
                null,
                null,
                min,
                max,
                page,
                size,
                null);
    }

    MockHttpServletRequestBuilder getSearch() {
        return get("/api/v1/public/properties/search")
                .param("city", "Hanoi")
                .param("checkIn", day.toString())
                .param("checkOut", day.plusDays(3).toString())
                .param("adults", "4")
                .param("children", "2")
                .param("rooms", "2");
    }

    @Test
    void httpPricesMultipleNightsOverrideZeroModifierAndRoundingLikeJavaCore() throws Exception {
        change(RoomType.class, room.getId(), r -> r.setBasePrice(new BigDecimal("100")));
        room.setBasePrice(new BigDecimal("100"));
        change(
                RatePlan.class,
                rate.getId(),
                r -> r.setPriceModifierPercent(new BigDecimal("0.50")));
        rate.setPriceModifierPercent(new BigDecimal("0.50"));
        var days =
                List.of(stock(room, 0, 5, null), stock(room, 1, 4, "200"), stock(room, 2, 3, "0"));
        stock(room, 3, 0, "99999");
        var request = request(3, 2, 4, 2, null, null, 0, 10);
        var reference =
                calculator.evaluate(validator.validate(request), room, rate, days).orElseThrow();
        var result = service.search(request);
        assertEquals(1, result.meta().totalElements());
        assertEquals(reference.totalPrice(), result.content().getFirst().totalPrice());
        assertEquals(new BigDecimal("604"), result.content().getFirst().totalPrice());
        mvc.perform(getSearch())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].totalPrice").value(604))
                .andExpect(jsonPath("$.data.content[0].minRoomsAvailable").value(3))
                .andExpect(jsonPath("$.data.content[0].quantity").value(2))
                .andExpect(jsonPath("$.data.content[0].nights").value(3));
    }

    @Test
    void missingMiddleNightCannotBeReplacedByCheckout() {
        stock(room, 0, 5, null);
        stock(room, 2, 5, null);
        stock(room, 3, 5, null);
        assertEquals(
                0, service.search(request(3, 1, 1, 0, null, null, 0, 10)).meta().totalElements());
    }

    @Test
    void anyNightUnderQuantityExcludesWholeStay() {
        stock(room, 0, 5, null);
        stock(room, 1, 1, null);
        stock(room, 2, 5, null);
        assertEquals(
                0, service.search(request(3, 2, 4, 0, null, null, 0, 10)).meta().totalElements());
    }

    @Test
    void separateAdultAndChildCapacityAndNoCrossRoomMixing() {
        full(room, 3, 1);
        var second = room(property, "100000", 1, 0);
        rate(second, "0");
        full(second, 3, 1);
        assertEquals(
                0, service.search(request(3, 2, 4, 0, null, null, 0, 10)).meta().totalElements());
        assertEquals(
                0, service.search(request(3, 1, 1, 2, null, null, 0, 10)).meta().totalElements());
        assertEquals(
                0, service.search(request(3, 1, 3, 0, null, null, 0, 10)).meta().totalElements());
    }

    @Test
    void cheapestEligiblePairChosenOncePerProperty() {
        full(room, 3, 5);
        rate(room, "50");
        var discounted = rate(room, "-10");
        var other = room(property, "100000", 2, 1);
        rate(other, "0");
        stock(other, 0, 5, null);
        var result = service.search(request(3, 2, 4, 2, null, null, 0, 10));
        assertEquals(1, result.meta().totalElements());
        assertEquals(discounted.getId(), result.content().getFirst().ratePlanId());
        assertEquals(new BigDecimal("2700000"), result.content().getFirst().totalPrice());
    }

    @Test
    void tiesSelectLowestRoomThenRateIdDeterministically() {
        full(room, 3, 5);
        rate(room, "0");
        var other = room(property, "500000", 2, 1);
        rate(other, "0");
        full(other, 3, 5);
        var result = service.search(request(3, 1, 1, 0, null, null, 0, 10)).content().getFirst();
        assertEquals(room.getId(), result.roomTypeId());
        assertEquals(rate.getId(), result.ratePlanId());
    }

    @Test
    void minPriceDoesNotSelectExpensiveAlternativeAfterCheapestFailsFilter() {
        full(room, 3, 5);
        rate(room, "100");
        assertEquals(
                0,
                service.search(request(3, 1, 1, 0, new BigDecimal("2000000"), null, 0, 10))
                        .meta()
                        .totalElements());
    }

    @Test
    void inclusiveTotalPriceBoundsUseStayQuantityNotBasePrice() {
        full(room, 3, 5);
        assertEquals(
                1,
                service.search(
                                request(
                                        3,
                                        2,
                                        4,
                                        2,
                                        new BigDecimal("3000000"),
                                        new BigDecimal("3000000"),
                                        0,
                                        10))
                        .meta()
                        .totalElements());
        assertEquals(
                0,
                service.search(request(3, 2, 4, 2, null, new BigDecimal("2999999"), 0, 10))
                        .meta()
                        .totalElements());
    }

    @Test
    void cityTypeAndStarFiltersAreAppliedInDatabase() throws Exception {
        full(room, 3, 5);
        var elsewhere = property("Danang", Property.PropertyType.HOTEL, (byte) 4);
        var elsewhereRoom = room(elsewhere, "1", 2, 1);
        rate(elsewhereRoom, "0");
        full(elsewhereRoom, 3, 5);
        mvc.perform(getSearch().param("propertyType", "HOTEL").param("starRating", "4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.meta.totalElements").value(1));
        mvc.perform(getSearch().param("propertyType", "VILLA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.meta.totalElements").value(0));
        mvc.perform(getSearch().param("starRating", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.meta.totalElements").value(0));
    }

    @Test
    void inactiveCatalogAtEveryLevelIsHidden() {
        full(room, 3, 5);
        change(
                Partner.class,
                property.getPartner().getId(),
                p -> p.setStatus(Partner.PartnerStatus.SUSPENDED));
        assertNoResult();
        change(
                Partner.class,
                property.getPartner().getId(),
                p -> p.setStatus(Partner.PartnerStatus.ACTIVE));
        change(Property.class, property.getId(), p -> p.setStatus(Property.PropertyStatus.PENDING));
        assertNoResult();
        change(Property.class, property.getId(), p -> p.setStatus(Property.PropertyStatus.ACTIVE));
        change(RoomType.class, room.getId(), r -> r.setStatus(RoomType.RoomStatus.INACTIVE));
        assertNoResult();
        change(RoomType.class, room.getId(), r -> r.setStatus(RoomType.RoomStatus.ACTIVE));
        change(RatePlan.class, rate.getId(), r -> r.setStatus(RatePlan.RateStatus.INACTIVE));
        assertNoResult();
        change(RatePlan.class, rate.getId(), r -> r.setStatus(RatePlan.RateStatus.ACTIVE));
        change(
                CancellationPolicy.class,
                policy.getId(),
                p -> p.setStatus(CancellationPolicy.PolicyStatus.INACTIVE));
        assertNoResult();
    }

    void assertNoResult() {
        assertEquals(
                0, service.search(request(3, 1, 1, 0, null, null, 0, 10)).meta().totalElements());
    }

    @Test
    void paginationOrdersCheapestOffersAndCountsPropertiesNotRates() {
        full(room, 3, 5);
        rate(room, "0");
        var cheapest = property("Hanoi", Property.PropertyType.HOTEL, (byte) 3);
        var cheapRoom = room(cheapest, "100000", 2, 1);
        rate(cheapRoom, "0");
        full(cheapRoom, 3, 5);
        var middle = property("Hanoi", Property.PropertyType.HOTEL, (byte) 3);
        var midRoom = room(middle, "200000", 2, 1);
        rate(midRoom, "0");
        full(midRoom, 3, 5);
        var first = service.search(request(3, 1, 1, 0, null, null, 0, 1));
        var second = service.search(request(3, 1, 1, 0, null, null, 1, 1));
        assertEquals(3, first.meta().totalElements());
        assertEquals(3, first.meta().totalPages());
        assertEquals(cheapest.getId(), first.content().getFirst().id());
        assertEquals(middle.getId(), second.content().getFirst().id());
        var empty = service.search(request(3, 1, 1, 0, null, null, 8, 1));
        assertTrue(empty.content().isEmpty());
        assertEquals(3, empty.meta().totalElements());
    }

    @Test
    void freeStayAndVeryLargeMoneyRetainDecimalPrecision() {
        full(room, 30, 10);
        change(
                RoomType.class,
                room.getId(),
                r -> r.setBasePrice(new BigDecimal("999999999999999")));
        change(RatePlan.class, rate.getId(), r -> r.setPriceModifierPercent(new BigDecimal("100")));
        assertEquals(
                new BigDecimal("599999999999999400"),
                service.search(request(30, 10, 20, 10, null, null, 0, 10))
                        .content()
                        .getFirst()
                        .totalPrice());
        change(
                RatePlan.class,
                rate.getId(),
                r -> r.setPriceModifierPercent(new BigDecimal("-100")));
        assertEquals(
                BigDecimal.ZERO,
                service.search(request(30, 10, 20, 10, BigDecimal.ZERO, BigDecimal.ZERO, 0, 10))
                        .content()
                        .getFirst()
                        .totalPrice());
    }

    @Test
    void tupleProjectionHasTwoStatementsAndNoWritesOrLazyEntityLoads() {
        full(room, 3, 5);
        var statistics = em.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        service.search(request(3, 1, 1, 0, null, null, 0, 10));
        assertEquals(2, statistics.getPrepareStatementCount());
        assertEquals(0, statistics.getEntityLoadCount());
        assertEquals(0, statistics.getEntityUpdateCount());
        assertEquals(0, statistics.getEntityInsertCount());
        assertEquals(5, stockRepository.findAll().getFirst().getRoomsAvailable());
    }

    @Test
    void responseDoesNotExposeInventoryInternalsOrFabricateReviewData() throws Exception {
        full(room, 3, 5);
        mvc.perform(getSearch())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].primaryImageUrl").isEmpty())
                .andExpect(jsonPath("$.data.content[0].reviewRating").isEmpty())
                .andExpect(jsonPath("$.data.content[0].reviewCount").value(0))
                .andExpect(jsonPath("$.data.content[0].totalRooms").doesNotExist())
                .andExpect(jsonPath("$.data.content[0].version").doesNotExist());
    }

    @Test
    void realHttpValidationAndReviewSortIsAvailable() throws Exception {
        mvc.perform(getSearch().param("sort", "reviewRating,desc")).andExpect(status().isOk());
        mvc.perform(get("/api/v1/public/properties/search")).andExpect(status().isBadRequest());
        mvc.perform(getSearch().param("minTotalPrice", "500").param("maxTotalPrice", "1"))
                .andExpect(status().isBadRequest());
        mvc.perform(
                        getSearch()
                                .param("page", Integer.toString(Integer.MAX_VALUE))
                                .param("size", "50"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void generatedSchemaContainsSearchIndexes() {
        assertEquals(
                2,
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM information_schema.STATISTICS WHERE"
                            + " TABLE_SCHEMA=DATABASE() AND TABLE_NAME='properties' AND"
                            + " INDEX_NAME='idx_properties_city_status'",
                        Integer.class));
        assertEquals(
                2,
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM information_schema.STATISTICS WHERE"
                            + " TABLE_SCHEMA=DATABASE() AND TABLE_NAME='room_availability' AND"
                            + " INDEX_NAME='uk_availability_room_date'",
                        Integer.class));
    }

    @Test
    void explainActualCountAndPageQueriesWithBoundValues() throws Exception {
        full(room, 7, 5);
        tx.executeWithoutResult(
                s -> {
                    for (int i = 0; i < 24; i++) {
                        var p =
                                property(
                                        i % 2 == 0 ? "Hanoi" : "Danang",
                                        Property.PropertyType.HOTEL,
                                        (byte) 3);
                        for (int j = 0; j < 2; j++) {
                            var r = room(p, Integer.toString(100000 + i * 1000 + j * 100), 2, 1);
                            rate(r, "0");
                            rate(r, "-5");
                            full(r, 7, 5);
                        }
                    }
                });
        var captured = new java.util.ArrayList<SearchSqlCapture.Statement>();
        SearchSqlCapture.CAPTURE.set(captured);
        try {
            assertEquals(
                    13,
                    service.search(request(3, 2, 4, 2, null, null, 0, 10)).meta().totalElements());
        } finally {
            SearchSqlCapture.CAPTURE.remove();
        }
        assertEquals(2, captured.size());
        Path evidence = Path.of("target/search-api-2026-10-29");
        Files.createDirectories(evidence);
        for (int i = 0; i < captured.size(); i++) {
            var statement = captured.get(i);
            String plan =
                    jdbc.queryForObject(
                            "EXPLAIN FORMAT=JSON " + statement.sql(),
                            String.class,
                            statement.parameters());
            assertTrue(plan.contains("room_availability") || plan.contains("DEPENDENT"));
            Files.writeString(
                    evidence.resolve("explain-" + (i == 0 ? "count" : "page") + ".json"), plan);
            Files.writeString(
                    evidence.resolve("query-" + (i == 0 ? "count" : "page") + ".sql"),
                    statement.sql());
        }
        Files.writeString(
                evidence.resolve("explain-fixture.txt"),
                "25 properties,49 rooms,97 rates,343 inventory rows; 13 Hanoi properties. Actual"
                    + " prepared SQL and bound values were passed to EXPLAIN. Not a production load"
                    + " test.");
    }

    @Test
    void countAndPageUseSameSnapshotWhileAnotherTransactionHidesProperty() throws Exception {
        full(room, 3, 5);
        var counted = new CountDownLatch(1);
        var continuePage = new CountDownLatch(1);
        try (var pool = Executors.newSingleThreadExecutor()) {
            var pending =
                    pool.submit(
                            () -> {
                                SearchSqlCapture.AFTER_COUNT.set(
                                        () -> {
                                            counted.countDown();
                                            try {
                                                if (!continuePage.await(10, TimeUnit.SECONDS)) {
                                                    throw new AssertionError(
                                                            "Page release timed out");
                                                }
                                            } catch (InterruptedException e) {
                                                Thread.currentThread().interrupt();
                                                throw new RuntimeException(e);
                                            }
                                        });
                                try {
                                    return service.search(request(3, 1, 1, 0, null, null, 0, 10));
                                } finally {
                                    SearchSqlCapture.AFTER_COUNT.remove();
                                }
                            });
            try {
                assertTrue(counted.await(10, TimeUnit.SECONDS));
                change(
                        Property.class,
                        property.getId(),
                        p -> p.setStatus(Property.PropertyStatus.INACTIVE));
                continuePage.countDown();
                var snapshot = pending.get(10, TimeUnit.SECONDS);
                assertEquals(1, snapshot.meta().totalElements());
                assertEquals(1, snapshot.content().size());
                assertEquals(
                        0,
                        service.search(request(3, 1, 1, 0, null, null, 0, 10))
                                .meta()
                                .totalElements());
            } finally {
                continuePage.countDown();
            }
        }
    }

    void reviewed(Property target, int score) {
        String key = java.util.UUID.randomUUID().toString();
        Long userId =
                jdbc.queryForObject(
                        "select user_id from partners where id=?",
                        Long.class,
                        target.getPartner().getId());
        jdbc.update(
                "insert into bookings"
                    + " (user_id,property_id,check_in_date,check_out_date,check_in_at,check_out_at,adults,children,contact_name,contact_email,contact_phone,original_price,discount_amount,total_price,currency,status,idempotency_key,request_hash,created_at)"
                    + " values (?,?,?, ?,?,"
                    + " ?,1,0,'Fixture','fixture@example.test','0900000000',0,0,0,'VND','COMPLETED',?,?,?)",
                userId,
                target.getId(),
                day.minusDays(3),
                day.minusDays(2),
                java.sql.Timestamp.from(java.time.Instant.now().minusSeconds(259200)),
                java.sql.Timestamp.from(java.time.Instant.now().minusSeconds(172800)),
                key,
                "a".repeat(64),
                java.sql.Timestamp.from(java.time.Instant.now()));
        Long bookingId =
                jdbc.queryForObject(
                        "select id from bookings where user_id=? and idempotency_key=?",
                        Long.class,
                        userId,
                        key);
        jdbc.update(
                "insert into reviews (booking_id,property_id,rating,comment,created_at,version)"
                    + " values (?,?,?,'Fixture',?,0)",
                bookingId,
                target.getId(),
                score,
                java.sql.Timestamp.from(java.time.Instant.now()));
    }

    @Test
    void reviewRankingUsesAllReviewsBeforePaginationAndKeepsCheapestRate() {
        full(room, 3, 5);
        reviewed(property, 3);
        reviewed(property, 5);
        var best = property("Hanoi", Property.PropertyType.HOTEL, (byte) 4);
        var expensive = room(best, "900000", 2, 1);
        rate(expensive, "0");
        full(expensive, 3, 5);
        reviewed(best, 5);
        var tied = property("Hanoi", Property.PropertyType.HOTEL, (byte) 4);
        var cheaper = room(tied, "700000", 2, 1);
        var cheapest = rate(cheaper, "-10");
        rate(cheaper, "20");
        full(cheaper, 3, 5);
        reviewed(tied, 5);
        var unrated = property("Hanoi", Property.PropertyType.HOTEL, (byte) 4);
        var cheap = room(unrated, "100", 2, 1);
        rate(cheap, "0");
        full(cheap, 3, 5);
        var base = request(3, 1, 1, 0, null, null, 0, 2);
        var sorted =
                new PropertySearchRequest(
                        base.city(),
                        base.checkIn(),
                        base.checkOut(),
                        base.adults(),
                        base.children(),
                        base.rooms(),
                        base.propertyType(),
                        base.starRating(),
                        base.minTotalPrice(),
                        base.maxTotalPrice(),
                        0,
                        2,
                        "reviewRating,desc");
        var first = service.search(sorted);
        assertEquals(4, first.meta().totalElements());
        assertEquals(
                List.of(tied.getId(), best.getId()),
                first.content().stream().map(PropertySearchResponse::id).toList());
        assertEquals(cheapest.getId(), first.content().getFirst().ratePlanId());
        assertEquals(new BigDecimal("5.00"), first.content().getFirst().reviewRating());
        var next =
                new PropertySearchRequest(
                        base.city(),
                        base.checkIn(),
                        base.checkOut(),
                        base.adults(),
                        base.children(),
                        base.rooms(),
                        base.propertyType(),
                        base.starRating(),
                        base.minTotalPrice(),
                        base.maxTotalPrice(),
                        1,
                        2,
                        "reviewRating,desc");
        var second = service.search(next);
        assertEquals(
                List.of(property.getId(), unrated.getId()),
                second.content().stream().map(PropertySearchResponse::id).toList());
        assertEquals(new BigDecimal("4.00"), second.content().getFirst().reviewRating());
        assertEquals(2L, second.content().getFirst().reviewCount());
        assertNull(second.content().get(1).reviewRating());
        assertEquals(0L, second.content().get(1).reviewCount());
        assertEquals(unrated.getId(), service.search(base).content().getFirst().id());
    }
}
