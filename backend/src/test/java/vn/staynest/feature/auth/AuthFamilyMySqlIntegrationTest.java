package vn.staynest.feature.auth;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import jakarta.persistence.EntityManager;
import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import vn.staynest.exception.InvalidRefreshTokenException;
import vn.staynest.feature.auth.dto.LoginRequest;
import vn.staynest.feature.user.*;
import vn.staynest.support.JdbcTestHooks;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;

@org.springframework.test.annotation.DirtiesContext(classMode = org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
@SpringBootTest(
        properties = {
            "spring.jpa.hibernate.ddl-auto=create-drop",
            "spring.jpa.show-sql=false",
            "spring.sql.init.mode=never",
            "spring.jpa.open-in-view=false",
            "logging.level.org.hibernate.SQL=DEBUG",
            "app.booking.expiry.enabled=false",
            "app.payment.refund.enabled=false",
            "app.auth.cookie.secure=false"
        })
@ActiveProfiles("auth-family-it")
@AutoConfigureMockMvc
@Import(JdbcTestHooks.class)
@EnabledIfEnvironmentVariable(named = "STAYNEST_MYSQL_TEST_URL", matches = ".+")
class AuthFamilyMySqlIntegrationTest {
    @DynamicPropertySource
    static void isolated(DynamicPropertyRegistry registry) {
        String url = System.getenv("STAYNEST_MYSQL_TEST_URL");
        if (url == null
                || !url.matches(
                        "jdbc:mysql://127\\.0\\.0\\.1:[0-9]{4,5}/staynest_inventory_it(?:\\?.*)?")
                || url.startsWith("jdbc:mysql://127.0.0.1:3306/")) {
            throw new IllegalStateException("Refusing unsafe Auth test datasource");
        }
        registry.add("spring.datasource.url", () -> url);
        registry.add("spring.datasource.username", () -> "root");
        registry.add(
                "spring.datasource.password",
                () -> Objects.toString(System.getenv("STAYNEST_MYSQL_TEST_PASSWORD"), ""));
    }

    @Autowired AuthService service;
    @Autowired UserRepository users;
    @Autowired RefreshTokenRepository tokens;
    @Autowired PasswordEncoder passwords;
    @Autowired JwtDecoder decoder;
    @Autowired EntityManager em;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager manager;
    @Autowired MockMvc mvc;
    TransactionTemplate tx;
    User user;
    final String password = "TestPassword123!";

    @BeforeEach
    void fixture() {
        tx = new TransactionTemplate(manager);
        jdbc.execute("DROP TRIGGER IF EXISTS auth_insert_failure");
        user = new User();
        user.setEmail("auth-" + UUID.randomUUID() + "@example.com");
        user.setFullName("Auth integration");
        user.setRole(User.UserRole.GUEST);
        user.setPasswordHash(passwords.encode(password));
        tx.executeWithoutResult(s -> users.saveAndFlush(user));
    }

    String token() {
        String raw = UUID.randomUUID().toString();
        var row = new RefreshToken();
        row.setUserId(user.getId());
        row.setTokenHash(hash(raw));
        row.setExpiresAt(LocalDateTime.now().plusHours(1));
        tx.executeWithoutResult(s -> tokens.saveAndFlush(row));
        return raw;
    }

    static String hash(String raw) {
        try {
            return HexFormat.of()
                    .formatHex(
                            MessageDigest.getInstance("SHA-256")
                                    .digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    MockHttpServletRequest request(String raw) {
        var request = new MockHttpServletRequest();
        request.setCookies(new Cookie("refresh_token", raw));
        return request;
    }

    record Outcome(boolean ok, MockHttpServletResponse response) {}

    Outcome refresh(String raw) {
        var response = new MockHttpServletResponse();
        try {
            var result = service.refresh(request(raw), response);
            assertEquals(user.getEmail(), decoder.decode(result.accessToken()).getSubject());
            return new Outcome(true, response);
        } catch (InvalidRefreshTokenException ex) {
            assertNull(response.getCookie("refresh_token"));
            return new Outcome(false, response);
        }
    }

    long count(boolean revoked) {
        return jdbc.queryForObject(
                "SELECT COUNT(*) FROM refresh_tokens WHERE user_id=? AND revoked=?",
                Long.class,
                user.getId(),
                revoked);
    }

    static void await(CountDownLatch latch) {
        try {
            assertTrue(latch.await(10, TimeUnit.SECONDS), "Timed out waiting for test latch");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        }
    }

    void waitForUserLock() throws Exception {
        long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(8);
        while (System.nanoTime() < until) {
            long waits =
                    jdbc.queryForObject(
                            "SELECT COUNT(*) FROM performance_schema.data_lock_waits w JOIN"
                                + " performance_schema.data_locks l ON"
                                + " w.REQUESTING_ENGINE_LOCK_ID=l.ENGINE_LOCK_ID WHERE"
                                + " l.OBJECT_SCHEMA=DATABASE() AND l.OBJECT_NAME='users'",
                            Long.class);
            if (waits > 0) {
                return;
            }
            Thread.sleep(25);
        }
        fail("Expected a real MySQL User lock wait");
    }

    String login() {
        var response = new MockHttpServletResponse();
        service.login(new LoginRequest(user.getEmail(), password), response);
        return response.getCookie("refresh_token").getValue();
    }

    String family(String raw) {
        return jdbc.queryForObject(
                "SELECT family_id FROM refresh_tokens WHERE token_hash=?", String.class, hash(raw));
    }

    String child(String raw) {
        var outcome = refresh(raw);
        assertTrue(outcome.ok());
        return outcome.response().getCookie("refresh_token").getValue();
    }

    boolean revoked(String raw) {
        return jdbc.queryForObject(
                "SELECT revoked FROM refresh_tokens WHERE token_hash=?", Boolean.class, hash(raw));
    }

    @Test
    void loginCreatesSeparateFamiliesAndRotationPreservesItsFamily() {
        String first = login(), second = login();
        assertNotNull(family(first));
        assertNotEquals(family(first), family(second));
        String next = child(first);
        assertEquals(family(first), family(next));
        assertTrue(revoked(first));
        assertFalse(revoked(next));
        assertFalse(revoked(second));
        assertNotEquals(next, hash(next));
    }

    @Test
    void replayCommitsFamilyRevocationBeforeReturningHttp401() throws Exception {
        var portalResponse = new MockHttpServletResponse();
        service.loginForPortal(new vn.staynest.feature.auth.dto.LoginRequest(user.getEmail(), password), portalResponse, AuthPortal.GUEST);
        String first = portalResponse.getCookie("guest_refresh_token").getValue(), other = login(), next = child(first);
        mvc.perform(
                        post("/api/v1/auth/guest/refresh")
                                .header("Origin", "http://localhost:3001")
                                .cookie(new Cookie("guest_refresh_token", first)))
                .andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist("Set-Cookie"));
        assertTrue(revoked(next));
        assertFalse(refresh(next).ok());
        assertFalse(revoked(other));
        assertTrue(refresh(other).ok());
    }

    @Test
    void evenExpiredRevokedParentRevokesItsLiveChild() {
        String first = login(), next = child(first);
        jdbc.update(
                "UPDATE refresh_tokens SET expires_at=? WHERE token_hash=?",
                LocalDateTime.now().minusDays(1),
                hash(first));
        assertFalse(refresh(first).ok());
        assertTrue(revoked(next));
        assertEquals(0, count(false));
    }

    @Test
    void logoutWithOldParentRevokesChildButKeepsOtherLogin() {
        String first = login(), other = login(), next = child(first);
        var response = new MockHttpServletResponse();
        service.logout(request(first), response);
        assertTrue(revoked(next));
        assertFalse(revoked(other));
        assertEquals(0, response.getCookie("refresh_token").getMaxAge());
        service.logout(request(first), new MockHttpServletResponse());
        assertFalse(revoked(other));
    }

    @Test
    void legacyNullFamilyRequiresLoginAndDoesNotRevokeNewFamilies() {
        String old = login(), legacyOther = login(), current = login();
        jdbc.update(
                "UPDATE refresh_tokens SET family_id=NULL WHERE token_hash IN (?,?)",
                hash(old),
                hash(legacyOther));
        assertFalse(refresh(old).ok());
        assertTrue(revoked(old));
        assertTrue(revoked(legacyOther));
        assertFalse(revoked(current));
        assertEquals(3, count(true) + count(false));
    }

    @Test
    void familyRevocationFailureRollsBackAndDoesNotClearCookie() {
        String first = login(), next = child(first);
        jdbc.execute(
                "CREATE TRIGGER auth_insert_failure BEFORE UPDATE ON refresh_tokens FOR EACH ROW "
                        + "SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='auth revoke failure'");
        var response = new MockHttpServletResponse();
        try {
            assertThrows(
                    org.springframework.dao.DataAccessException.class,
                    () -> service.logout(request(first), response));
            assertNull(response.getCookie("refresh_token"));
        } finally {
            jdbc.execute("DROP TRIGGER IF EXISTS auth_insert_failure");
        }
        assertFalse(revoked(next));
        assertFalse(refresh(first).ok());
        assertTrue(revoked(next));
    }

    @Test
    void sameFamilyValueOnAnotherUserCannotBeRevoked() {
        String first = login();
        var another = new User();
        another.setEmail(UUID.randomUUID() + "@example.com");
        another.setFullName("Other User");
        another.setPasswordHash(passwords.encode(password));
        tx.executeWithoutResult(s -> users.saveAndFlush(another));
        var foreign = new RefreshToken();
        foreign.setUserId(another.getId());
        foreign.setFamilyId(family(first));
        foreign.setTokenHash(hash("foreign-test-token"));
        foreign.setExpiresAt(LocalDateTime.now().plusHours(1));
        tx.executeWithoutResult(s -> tokens.saveAndFlush(foreign));
        service.logout(request(first), new MockHttpServletResponse());
        assertFalse(revoked("foreign-test-token"));
    }

    @Test
    void refreshFirstThenLogoutWaitsForUserAndRevokesCommittedChild() throws Exception {
        String raw = login();
        var held = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var refreshing =
                    pool.submit(
                            () -> {
                                JdbcTestHooks.AFTER_AUTH_TOKEN_INSERT.set(
                                        () -> {
                                            held.countDown();
                                            await(release);
                                        });
                                try {
                                    return refresh(raw);
                                } finally {
                                    JdbcTestHooks.AFTER_AUTH_TOKEN_INSERT.remove();
                                }
                            });
            Future<?> logout = null;
            try {
                await(held);
                logout =
                        pool.submit(
                                () -> service.logout(request(raw), new MockHttpServletResponse()));
                waitForUserLock();
            } finally {
                release.countDown();
            }
            var outcome = refreshing.get(15, TimeUnit.SECONDS);
            logout.get(15, TimeUnit.SECONDS);
            assertTrue(outcome.ok());
            assertTrue(revoked(outcome.response().getCookie("refresh_token").getValue()));
        }
        assertEquals(0, count(false));
        assertEquals(2, count(true));
    }

    @Test
    void logoutFirstThenRefreshWaitsForUserAndCannotCreateChild() throws Exception {
        String raw = login();
        var held = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var logout =
                    pool.submit(
                            () -> {
                                JdbcTestHooks.AFTER_AUTH_TOKEN_UPDATE.set(
                                        () -> {
                                            held.countDown();
                                            await(release);
                                        });
                                try {
                                    service.logout(request(raw), new MockHttpServletResponse());
                                } finally {
                                    JdbcTestHooks.AFTER_AUTH_TOKEN_UPDATE.remove();
                                }
                            });
            Future<Outcome> refreshing = null;
            try {
                await(held);
                refreshing = pool.submit(() -> refresh(raw));
                waitForUserLock();
            } finally {
                release.countDown();
            }
            logout.get(15, TimeUnit.SECONDS);
            assertFalse(refreshing.get(15, TimeUnit.SECONDS).ok());
        }
        assertEquals(0, count(false));
        assertEquals(1, count(true));
    }

    @Autowired RefreshTokenCleanup cleanup;

    @Test
    void tokenCleanupKeepsReplayWindowAndCurrentSessions() {
        String old = login(), recent = login(), current = login();
        jdbc.update(
                "UPDATE refresh_tokens SET expires_at=? WHERE token_hash=?",
                LocalDateTime.now().minusDays(40),
                hash(old));
        jdbc.update(
                "UPDATE refresh_tokens SET expires_at=? WHERE token_hash=?",
                LocalDateTime.now().minusDays(1),
                hash(recent));
        var worker =
                new RefreshTokenCleanupWorker(
                        tokens, cleanup, java.time.Clock.systemUTC(), 30, 100, "");
        worker.run();
        assertTrue(tokens.findByTokenHash(hash(old)).isEmpty());
        assertTrue(tokens.findByTokenHash(hash(recent)).isPresent());
        assertTrue(tokens.findByTokenHash(hash(current)).isPresent());
        assertTrue(refresh(current).ok());
    }

    @Test
    void loginStoresUtcAndLegacyRotationUpgradesOnlyNewChild() {
        String first = login();
        assertTrue(
                jdbc.queryForObject(
                        "SELECT timestamps_utc FROM refresh_tokens WHERE token_hash=?",
                        Boolean.class,
                        hash(first)));
        String legacy = token();
        assertFalse(
                jdbc.queryForObject(
                        "SELECT timestamps_utc FROM refresh_tokens WHERE token_hash=?",
                        Boolean.class,
                        hash(legacy)));
        String next = child(legacy);
        assertTrue(
                jdbc.queryForObject(
                        "SELECT timestamps_utc FROM refresh_tokens WHERE token_hash=?",
                        Boolean.class,
                        hash(next)));
        assertFalse(
                jdbc.queryForObject(
                        "SELECT timestamps_utc FROM refresh_tokens WHERE token_hash=?",
                        Boolean.class,
                        hash(legacy)));
    }

    @Test
    void cleanupRechecksInstantAtRetentionBoundary() {
        String raw = login();
        var now = java.time.Instant.now();
        jdbc.update(
                "UPDATE refresh_tokens SET expires_at=? WHERE token_hash=?",
                java.time.LocalDateTime.ofInstant(
                        now.minus(java.time.Duration.ofDays(30)).plusSeconds(3600),
                        java.time.ZoneOffset.UTC),
                hash(raw));
        var worker =
                new RefreshTokenCleanupWorker(
                        tokens,
                        cleanup,
                        java.time.Clock.fixed(now, java.time.ZoneOffset.UTC),
                        30,
                        100,
                        "Asia/Ho_Chi_Minh");
        worker.run();
        assertTrue(
                tokens.findByTokenHash(hash(raw)).isPresent(),
                "Token inside retention was deleted");
        new RefreshTokenCleanupWorker(
                        tokens,
                        cleanup,
                        java.time.Clock.fixed(now.plusSeconds(7200), java.time.ZoneOffset.UTC),
                        30,
                        100,
                        "Asia/Ho_Chi_Minh")
                .run();
        assertTrue(
                tokens.findByTokenHash(hash(raw)).isEmpty(),
                "Token beyond retention was not deleted");
    }
    @Test void rawMysqlExpiryIsUtcWithoutJdbcTimezoneRoundTrip(){String raw=login();String value=jdbc.queryForObject("SELECT DATE_FORMAT(expires_at,'%Y-%m-%d %H:%i:%s') FROM refresh_tokens WHERE token_hash=?",String.class,hash(raw));var expiry=java.time.LocalDateTime.parse(value,java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")).toInstant(java.time.ZoneOffset.UTC);assertTrue(java.time.Duration.between(java.time.Instant.now().plus(java.time.Duration.ofDays(3)),expiry).abs().toSeconds()<10,"Raw MySQL timestamp must store UTC");}
}
