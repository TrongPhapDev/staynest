package vn.staynest.feature.search;

import static org.junit.jupiter.api.Assertions.*;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.*;
import org.springframework.transaction.*;
import org.springframework.transaction.support.TransactionTemplate;

import vn.staynest.feature.cancellationpolicy.*;
import vn.staynest.feature.partneraccount.*;
import vn.staynest.feature.partneraccount.dto.*;
import vn.staynest.feature.property.*;
import vn.staynest.feature.property.dto.*;
import vn.staynest.feature.rateplan.*;
import vn.staynest.feature.rateplan.dto.*;
import vn.staynest.feature.roomtype.*;
import vn.staynest.feature.roomtype.dto.*;
import vn.staynest.feature.user.*;

import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;

@org.springframework.test.annotation.DirtiesContext(classMode = org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
@SpringBootTest(
        properties = {
            "spring.jpa.hibernate.ddl-auto=create-drop",
            "spring.jpa.show-sql=false",
            "spring.flyway.enabled=false",
            "app.seed-data=false",
            "app.media.seed=false",
            "app.booking.expiry.enabled=false"
        })
@EnabledIfEnvironmentVariable(named = "STAYNEST_MYSQL_TEST_URL", matches = ".+")
class CatalogLifecycleMySqlIntegrationTest {
    @DynamicPropertySource
    static void database(DynamicPropertyRegistry r) {
        SearchMySqlIntegrationTest.isolated(r);
    }

    @Autowired EntityManager em;
    @Autowired PlatformTransactionManager manager;
    @Autowired PartnerService partners;
    @Autowired PropertyService properties;
    @Autowired RoomTypeService rooms;
    @Autowired RatePlanService rates;
    @Autowired JdbcTemplate jdbc;
    TransactionTemplate tx;
    User admin, target;

    @BeforeEach
    void setup() {
        tx = new TransactionTemplate(manager);
        admin = user(User.UserRole.ADMIN);
        target = user(User.UserRole.GUEST);
    }

    User user(User.UserRole role) {
        var u = new User();
        u.setEmail(UUID.randomUUID() + "@example.test");
        u.setFullName("Fixture");
        u.setPasswordHash("fixture");
        u.setRole(role);
        u.setStatus(User.UserStatus.ACTIVE);
        tx.executeWithoutResult(s -> em.persist(u));
        return u;
    }

    <T> T as(User user, java.util.function.Supplier<T> action) {
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        user.getEmail(),
                        "test",
                        List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole()))));
        SecurityContextHolder.setContext(context);
        try {
            return action.get();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void twoAdminRequestsCreateOnlyOnePartnerAndConsistentRole() throws Exception {
        var start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var tasks = new ArrayList<Future<String>>();
            for (int i = 0; i < 2; i++)
                tasks.add(
                        pool.submit(
                                () -> {
                                    start.await();
                                    return as(
                                            admin,
                                            () -> {
                                                try {
                                                    partners.create(
                                                            new CreatePartnerRequest(
                                                                    target.getId(), "Fixture"));
                                                    return "created";
                                                } catch (
                                                        vn.staynest.exception
                                                                        .DuplicateResourceException
                                                                ex) {
                                                    return "duplicate";
                                                }
                                            });
                                }));
            start.countDown();
            var outcomes = new ArrayList<String>();
            for (var task : tasks) outcomes.add(task.get(15, TimeUnit.SECONDS));
            assertEquals(1, Collections.frequency(outcomes, "created"));
            assertEquals(1, Collections.frequency(outcomes, "duplicate"));
        }
        assertEquals(
                1L,
                jdbc.queryForObject(
                        "select count(*) from partners where user_id=?",
                        Long.class,
                        target.getId()));
        assertEquals(
                "PARTNER",
                jdbc.queryForObject(
                        "select role from users where id=?", String.class, target.getId()));
    }

    @Test
    void roleUpdateFailureRollsBackPartnerInsert() {
        jdbc.execute(
                "create trigger fail_partner_role before update on users for each row begin if"
                    + " new.id="
                        + target.getId()
                        + " then signal sqlstate '45000' set message_text='isolated role failure';"
                        + " end if; end");
        try {
            assertThrows(
                    org.springframework.dao.DataAccessException.class,
                    () ->
                            as(
                                    admin,
                                    () ->
                                            partners.create(
                                                    new CreatePartnerRequest(
                                                            target.getId(), "Fixture"))));
        } finally {
            jdbc.execute("drop trigger fail_partner_role");
        }
        assertEquals(
                0L,
                jdbc.queryForObject(
                        "select count(*) from partners where user_id=?",
                        Long.class,
                        target.getId()));
        assertEquals(
                "GUEST",
                jdbc.queryForObject(
                        "select role from users where id=?", String.class, target.getId()));
    }

    @Test
    void catalogChainPreservesForeignKeysAndSuspendedPartnerCannotCreateRoom() {
        var partner =
                as(
                        admin,
                        () -> partners.create(new CreatePartnerRequest(target.getId(), "Fixture")));
        as(
                admin,
                () ->
                        partners.update(
                                partner.id(),
                                new UpdatePartnerRequest(null, Partner.PartnerStatus.ACTIVE)));
        target.setRole(User.UserRole.PARTNER);
        var property =
                as(
                        target,
                        () ->
                                properties.create(
                                        new CreatePropertyRequest(
                                                null,
                                                "Fixture",
                                                Property.PropertyType.HOTEL,
                                                (byte) 3,
                                                "Hanoi",
                                                "Fixture address",
                                                null,
                                                null,
                                                "Fixture")));
        var room =
                as(
                        target,
                        () ->
                                rooms.create(
                                        new CreateRoomTypeRequest(
                                                property.id(),
                                                "Fixture",
                                                null,
                                                2,
                                                0,
                                                BigDecimal.TEN,
                                                RoomType.RoomStatus.ACTIVE)));
        var policy = new CancellationPolicy();
        policy.setName("Fixture");
        policy.setStatus(CancellationPolicy.PolicyStatus.ACTIVE);
        policy.setFreeCancelBeforeHours(24);
        policy.setPenaltyPercent(BigDecimal.TEN);
        tx.executeWithoutResult(s -> em.persist(policy));
        var rate =
                as(
                        target,
                        () ->
                                rates.create(
                                        new CreateRatePlanRequest(
                                                room.id(),
                                                policy.getId(),
                                                "Fixture",
                                                true,
                                                BigDecimal.ZERO,
                                                RatePlan.RateStatus.ACTIVE)));
        assertNotNull(rate.id());
        assertThrows(
                vn.staynest.exception.ResourceConflictException.class,
                () ->
                        as(
                                admin,
                                () -> {
                                    partners.delete(partner.id());
                                    return null;
                                }));
        assertEquals(
                1L,
                jdbc.queryForObject(
                        "select count(*) from rate_plans where id=?", Long.class, rate.id()));
        as(
                admin,
                () ->
                        partners.update(
                                partner.id(),
                                new UpdatePartnerRequest(null, Partner.PartnerStatus.SUSPENDED)));
        assertThrows(
                org.springframework.security.access.AccessDeniedException.class,
                () ->
                        as(
                                target,
                                () ->
                                        rooms.create(
                                                new CreateRoomTypeRequest(
                                                        property.id(),
                                                        "Blocked",
                                                        null,
                                                        2,
                                                        0,
                                                        BigDecimal.TEN,
                                                        RoomType.RoomStatus.ACTIVE))));
        assertEquals(
                1L,
                jdbc.queryForObject(
                        "select count(*) from room_types where property_id=?",
                        Long.class,
                        property.id()));
    }
}
