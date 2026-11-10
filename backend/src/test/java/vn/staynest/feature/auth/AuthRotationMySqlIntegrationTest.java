package vn.staynest.feature.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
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
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@org.springframework.test.annotation.DirtiesContext(classMode = org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
@SpringBootTest(properties = { "spring.jpa.hibernate.ddl-auto=create-drop", "spring.jpa.show-sql=false",
        "spring.sql.init.mode=never", "spring.jpa.open-in-view=false", "logging.level.org.hibernate.SQL=DEBUG", "app.booking.expiry.enabled=false",
        "app.payment.refund.enabled=false", "app.auth.cookie.secure=false" })
@ActiveProfiles("auth-rotation-it")
@AutoConfigureMockMvc
@Import(JdbcTestHooks.class)
@EnabledIfEnvironmentVariable(named = "STAYNEST_MYSQL_TEST_URL", matches = ".+")
class AuthRotationMySqlIntegrationTest {
    @DynamicPropertySource
    static void isolated(DynamicPropertyRegistry registry) {
        String url = System.getenv("STAYNEST_MYSQL_TEST_URL");
        if (url == null || !url.matches("jdbc:mysql://127\\.0\\.0\\.1:[0-9]{4,5}/staynest_inventory_it(?:\\?.*)?")
                || url.startsWith("jdbc:mysql://127.0.0.1:3306/")) {
            throw new IllegalStateException("Refusing unsafe Auth test datasource");
        }
        registry.add("spring.datasource.url", () -> url);
        registry.add("spring.datasource.username", () -> "root");
        registry.add("spring.datasource.password",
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
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(raw.getBytes(StandardCharsets.UTF_8))); }
        catch (Exception e) { throw new IllegalStateException(e); }
    }

    MockHttpServletRequest request(String raw) {
        var request = new MockHttpServletRequest();
        request.setCookies(new Cookie("refresh_token", raw));
        return request;
    }

    record Outcome(boolean ok, MockHttpServletResponse response) { }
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
        return jdbc.queryForObject("SELECT COUNT(*) FROM refresh_tokens WHERE user_id=? AND revoked=?",
                Long.class, user.getId(), revoked);
    }

    static void await(CountDownLatch latch) {
        try { assertTrue(latch.await(10, TimeUnit.SECONDS), "Timed out waiting for test latch"); }
        catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new AssertionError(e); }
    }

    void waitForUserLock() throws Exception {
        long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(8);
        while (System.nanoTime() < until) {
            long waits = jdbc.queryForObject("SELECT COUNT(*) FROM performance_schema.data_lock_waits w "
                    + "JOIN performance_schema.data_locks l ON w.REQUESTING_ENGINE_LOCK_ID=l.ENGINE_LOCK_ID "
                    + "WHERE l.OBJECT_SCHEMA=DATABASE() AND l.OBJECT_NAME='users'", Long.class);
            if (waits > 0) { return; }
            Thread.sleep(25);
        }
        fail("Expected a real MySQL User lock wait");
    }

    @Test
    void activeLoginUsesRealPasswordAndJwtAndStoresOnlyRefreshHash() throws Exception {
        var response = new MockHttpServletResponse();
        var result = service.login(new LoginRequest(user.getEmail(), password), response);
        var jwt = decoder.decode(result.accessToken());
        assertEquals(user.getEmail(), jwt.getSubject());
        assertEquals("GUEST", jwt.getClaimAsString("role"));
        assertFalse(response.getCookie("refresh_token").getSecure());
        assertEquals("Lax", response.getCookie("refresh_token").getAttribute("SameSite"));
        var raw = response.getCookie("refresh_token").getValue();
        assertEquals(1, count(false));
        assertNotEquals(raw, jdbc.queryForObject("SELECT token_hash FROM refresh_tokens WHERE user_id=?",
                String.class, user.getId()));
        assertEquals(hash(raw), jdbc.queryForObject("SELECT token_hash FROM refresh_tokens WHERE user_id=?",
                String.class, user.getId()));
    }

    @Test
    void lockedUserCannotLoginOrRefreshOverHttp() throws Exception {
        String raw = token();
        tx.executeWithoutResult(s -> users.findById(user.getId()).orElseThrow().setStatus(User.UserStatus.LOCKED));
        mvc.perform(post("/api/v1/auth/guest/login").contentType("application/json")
                .content("{\"email\":\"" + user.getEmail() + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isUnauthorized()).andExpect(header().doesNotExist("Set-Cookie"));
        mvc.perform(post("/api/v1/auth/guest/refresh").header("Origin","http://localhost:3001").cookie(new Cookie("refresh_token", raw)))
                .andExpect(status().isUnauthorized()).andExpect(header().doesNotExist("Set-Cookie"));
        assertEquals(1, count(false));
        assertEquals(0, count(true));
    }

    @Test
    void twoRequestsThatBothReadValidTokenOnlyCreateOneChild() throws Exception {
        String raw = token();
        var probed = new CountDownLatch(2);
        var release = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            Callable<Outcome> attempt = () -> {
                JdbcTestHooks.AFTER_AUTH_TOKEN_PROBE.set(() -> { probed.countDown(); await(release); });
                try { return refresh(raw); }
                finally { JdbcTestHooks.AFTER_AUTH_TOKEN_PROBE.remove(); }
            };
            var a = pool.submit(attempt);
            var b = pool.submit(attempt);
            try { await(probed); } finally { release.countDown(); }
            var results = List.of(a.get(15, TimeUnit.SECONDS), b.get(15, TimeUnit.SECONDS));
            assertEquals(1, results.stream().filter(Outcome::ok).count());
        }
        assertEquals(0, count(false));
        assertEquals(2, count(true));
        assertFalse(refresh(raw).ok());
        assertEquals(0, count(false));
    }

    @Test
    void waitingRefreshSeesUserLockCommittedBeforeItCanIssue() throws Exception {
        String raw = token();
        try (var pool = Executors.newSingleThreadExecutor()) {
            var pending = new java.util.concurrent.atomic.AtomicReference<Future<Outcome>>();
            tx.executeWithoutResult(s -> {
                var locked = users.findById(user.getId()).orElseThrow();
                pending.set(pool.submit(() -> refresh(raw)));
                try { waitForUserLock(); } catch (Exception e) { throw new AssertionError(e); }
                locked.setStatus(User.UserStatus.LOCKED);
            });
            assertFalse(pending.get().get(15, TimeUnit.SECONDS).ok());
        }
        assertEquals(1, count(false));
        assertEquals(0, count(true));
    }

    @Test
    void loginRefreshesUserLoadedByPasswordAuthenticationAfterWaitingForLock() throws Exception {
        try (var pool = Executors.newSingleThreadExecutor()) {
            var pending = new java.util.concurrent.atomic.AtomicReference<Future<Boolean>>();
            tx.executeWithoutResult(s -> {
                var locked = users.findById(user.getId()).orElseThrow();
                pending.set(pool.submit(() -> {
                    var response = new MockHttpServletResponse();
                    try {
                        service.login(new LoginRequest(user.getEmail(), password), response);
                        return true;
                    } catch (org.springframework.security.authentication.LockedException ex) {
                        assertNull(response.getCookie("refresh_token"));
                        return false;
                    }
                }));
                try { waitForUserLock(); } catch (Exception e) { throw new AssertionError(e); }
                locked.setStatus(User.UserStatus.LOCKED);
            });
            assertFalse(pending.get().get(15, TimeUnit.SECONDS));
        }
        assertEquals(0, count(false));
    }

    @Test
    void newTokenInsertFailureRollsBackOldTokenRevocation() {
        String raw = token();
        jdbc.execute("CREATE TRIGGER auth_insert_failure BEFORE INSERT ON refresh_tokens FOR EACH ROW "
                + "SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='auth test insert failure'");
        try {
            assertThrows(org.springframework.dao.DataAccessException.class, () -> refresh(raw));
        } finally { jdbc.execute("DROP TRIGGER IF EXISTS auth_insert_failure"); }
        assertEquals(0, count(true));
        assertEquals(1, count(false));
        assertTrue(refresh(raw).ok());
    }

    @Test
    void twoDifferentTokensOfSameUserCanEachRotate() throws Exception {
        var a = token();
        var b = token();
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> refresh(a));
            var second = pool.submit(() -> refresh(b));
            assertTrue(first.get(15, TimeUnit.SECONDS).ok());
            assertTrue(second.get(15, TimeUnit.SECONDS).ok());
        }
        assertEquals(2, count(false));
        assertEquals(2, count(true));
    }
}

