package vn.staynest.feature.user;

import jakarta.persistence.EntityManager;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.staynest.feature.auth.*;
import vn.staynest.feature.auth.dto.LoginRequest;
import vn.staynest.feature.user.dto.UpdateUserStatusRequest;
import vn.staynest.exception.InvalidRefreshTokenException;
import vn.staynest.security.SecurityUtil;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@org.springframework.test.annotation.DirtiesContext(classMode = org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
@SpringBootTest(properties={"spring.jpa.hibernate.ddl-auto=create-drop", "spring.jpa.show-sql=false",
        "spring.sql.init.mode=never", "app.seed-data=false", "app.media.seed=false",
        "app.booking.expiry.enabled=false", "app.payment.refund.enabled=false"})
@EnabledIfEnvironmentVariable(named="STAYNEST_MYSQL_TEST_URL",matches=".+")
class UserAdminMySqlIntegrationTest {
    @DynamicPropertySource static void isolated(DynamicPropertyRegistry r) {
        String url=System.getenv("STAYNEST_MYSQL_TEST_URL");
        if(url==null || !url.matches("jdbc:mysql://127\\.0\\.0\\.1:[0-9]{4,5}/staynest_inventory_it(?:\\?.*)?")
                || url.contains(":3306/")) throw new IllegalStateException("Refusing non-isolated DB");
        r.add("spring.datasource.url",()->url); r.add("spring.datasource.username",()->"root");
        r.add("spring.datasource.password",()->Objects.toString(System.getenv("STAYNEST_MYSQL_TEST_PASSWORD"),""));
    }
    @Autowired UserAdminService service;
    @Autowired AuthService auth;
    @Autowired UserRepository users;
    @Autowired RefreshTokenRepository tokens;
    @Autowired EntityManager em;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager manager;
    @Autowired PasswordEncoder passwords;
    @MockitoBean SecurityUtil security;
    User admin,target;
    TransactionTemplate tx;

    @BeforeEach void fixture() {
        tx=new TransactionTemplate(manager);
        jdbc.execute("DROP TRIGGER IF EXISTS user_admin_token_failure");
        tx.executeWithoutResult(s->{admin=create(User.UserRole.ADMIN);target=create(User.UserRole.GUEST);});
        when(security.getCurrentUserEmail()).thenReturn(admin.getEmail());
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                        admin.getEmail(),"unused",List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_ADMIN"))));
    }
    @AfterEach void cleanup() {
        jdbc.execute("DROP TRIGGER IF EXISTS user_admin_token_failure");
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
    }
    User create(User.UserRole role) {
        var u=new User();u.setEmail(UUID.randomUUID()+"@example.test");u.setFullName("Isolated User");
        u.setRole(role);u.setPasswordHash(passwords.encode("TestPassword123!"));return users.saveAndFlush(u);
    }
    String token() {
        String raw=UUID.randomUUID().toString();
        tx.executeWithoutResult(s->{var t=new RefreshToken();t.setUserId(target.getId());t.setTokenHash(hash(raw));
            t.setExpiresAt(LocalDateTime.now().plusHours(1));tokens.saveAndFlush(t);});return raw;
    }
    String hash(String value) {
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));}
        catch(Exception ex){throw new IllegalStateException(ex);}
    }
    MockHttpServletRequest request(String raw) {
        var r=new MockHttpServletRequest();r.setCookies(new Cookie("refresh_token",raw));return r;
    }
    long activeTokens() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM refresh_tokens WHERE user_id=? AND revoked=false",Long.class,target.getId());
    }
    String status() {return jdbc.queryForObject("SELECT status FROM users WHERE id=?",String.class,target.getId());}
    void authenticateAdmin() {
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(admin.getEmail(),"unused",
                        List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_ADMIN"))));
    }

    @Test void lockRevokesAllSessionsAndUnlockDoesNotReactivateOldCookies() {
        String old=token();token();
        service.updateStatus(target.getId(),new UpdateUserStatusRequest(User.UserStatus.LOCKED));
        assertEquals("LOCKED",status());assertEquals(0,activeTokens());
        assertThrows(InvalidRefreshTokenException.class,()->auth.refresh(request(old),new MockHttpServletResponse()));
        service.updateStatus(target.getId(),new UpdateUserStatusRequest(User.UserStatus.ACTIVE));
        assertThrows(InvalidRefreshTokenException.class,()->auth.refresh(request(old),new MockHttpServletResponse()));
        var response=new MockHttpServletResponse();
        auth.login(new LoginRequest(target.getEmail(),"TestPassword123!"),response);
        assertNotNull(response.getCookie("refresh_token"));assertEquals(1,activeTokens());
    }

    @Test void tokenWriteFailureRollsBackUserStatusAndAllRevocations() {
        token();token();
        jdbc.execute("CREATE TRIGGER user_admin_token_failure BEFORE UPDATE ON refresh_tokens FOR EACH ROW "
                +"SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='isolated token write failure'");
        assertThrows(RuntimeException.class,()->service.updateStatus(target.getId(),new UpdateUserStatusRequest(User.UserStatus.LOCKED)));
        assertEquals("ACTIVE",status());assertEquals(2,activeTokens());
    }

    @Test void lockAndRefreshRaceLeavesNoLiveChildToken() throws Exception {
        String raw=token();var pool=Executors.newFixedThreadPool(2);var start=new CountDownLatch(1);
        try {
            var refresh=pool.submit(()->{assertTrue(start.await(5,TimeUnit.SECONDS));
                try {auth.refresh(request(raw),new MockHttpServletResponse());} catch(InvalidRefreshTokenException expected) { }
                return true;});
            var lock=pool.submit(()->{authenticateAdmin();try {assertTrue(start.await(5,TimeUnit.SECONDS));
                service.updateStatus(target.getId(),new UpdateUserStatusRequest(User.UserStatus.LOCKED));return true;
            } finally {org.springframework.security.core.context.SecurityContextHolder.clearContext();}});
            start.countDown();assertTrue(refresh.get(20,TimeUnit.SECONDS));assertTrue(lock.get(20,TimeUnit.SECONDS));
            assertEquals("LOCKED",status());assertEquals(0,activeTokens());
        } finally {pool.shutdownNow();assertTrue(pool.awaitTermination(5,TimeUnit.SECONDS));}
    }

    @Test void adminWaitsForUserLockAndRevokesChildCommittedWhileWaiting() throws Exception {
        token();var locked=new CountDownLatch(1);var release=new CountDownLatch(1);
        var pool=Executors.newFixedThreadPool(2);
        try {
            var writer=pool.submit(()->{tx.executeWithoutResult(state->{
                users.findById(target.getId()).orElseThrow();
                var child=new RefreshToken();child.setUserId(target.getId());
                child.setTokenHash(hash(UUID.randomUUID().toString()));
                child.setExpiresAt(LocalDateTime.now().plusHours(1));tokens.saveAndFlush(child);
                locked.countDown();
                try {assertTrue(release.await(12,TimeUnit.SECONDS));}
                catch(InterruptedException ex){Thread.currentThread().interrupt();throw new AssertionError(ex);}
            });return true;});
            assertTrue(locked.await(5,TimeUnit.SECONDS));
            var locker=pool.submit(()->{authenticateAdmin();try {
                service.updateStatus(target.getId(),new UpdateUserStatusRequest(User.UserStatus.LOCKED));return true;
            }finally{org.springframework.security.core.context.SecurityContextHolder.clearContext();}});
            long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(8);boolean waiting=false;
            while(System.nanoTime()<until) {
                Long count=jdbc.queryForObject("SELECT COUNT(*) FROM performance_schema.data_lock_waits w "
                        +"JOIN performance_schema.data_locks l ON w.REQUESTING_ENGINE_LOCK_ID=l.ENGINE_LOCK_ID "
                        +"WHERE l.OBJECT_SCHEMA=DATABASE() AND l.OBJECT_NAME='users'",Long.class);
                if(count>0){waiting=true;break;}Thread.sleep(25);
            }
            assertTrue(waiting,"Expected actual MySQL User lock wait");
            assertFalse(locker.isDone());release.countDown();
            assertTrue(writer.get(15,TimeUnit.SECONDS));assertTrue(locker.get(15,TimeUnit.SECONDS));
            assertEquals("LOCKED",status());assertEquals(0,activeTokens());
        } finally {release.countDown();pool.shutdownNow();assertTrue(pool.awaitTermination(5,TimeUnit.SECONDS));}
    }

    @Test void listFiltersRoleAndStatusBeforePagingAndCount() {
        service.updateStatus(target.getId(),new UpdateUserStatusRequest(User.UserStatus.LOCKED));
        var page=service.list(0,50,User.UserRole.GUEST,User.UserStatus.LOCKED);
        assertTrue(page.content().stream().anyMatch(u->u.id().equals(target.getId())));
        assertTrue(page.content().stream().allMatch(u->u.role()==User.UserRole.GUEST && u.status()==User.UserStatus.LOCKED));
        var empty=service.list(1000,50,User.UserRole.GUEST,User.UserStatus.LOCKED);
        assertTrue(empty.content().isEmpty());assertEquals(page.meta().totalElements(),empty.meta().totalElements());
    }
}
