package vn.staynest.feature.user;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.staynest.feature.auth.*;
import vn.staynest.feature.user.dto.UpdateProfileRequest;
import vn.staynest.security.SecurityUtil;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@org.springframework.test.annotation.DirtiesContext(classMode = org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
@SpringBootTest(properties={"spring.jpa.hibernate.ddl-auto=create-drop","spring.jpa.show-sql=false",
        "spring.sql.init.mode=never","app.seed-data=false","app.media.seed=false",
        "app.booking.expiry.enabled=false","app.payment.refund.enabled=false"})
@EnabledIfEnvironmentVariable(named="STAYNEST_MYSQL_TEST_URL",matches=".+")
class UserProfileMySqlIntegrationTest {
    @DynamicPropertySource static void isolated(DynamicPropertyRegistry r) {
        String url=System.getenv("STAYNEST_MYSQL_TEST_URL");
        if(url==null || !url.matches("jdbc:mysql://127\\.0\\.0\\.1:[0-9]{4,5}/staynest_inventory_it(?:\\?.*)?")
                || url.contains(":3306/"))throw new IllegalStateException("Refusing non-isolated DB");
        r.add("spring.datasource.url",()->url);r.add("spring.datasource.username",()->"root");
        r.add("spring.datasource.password",()->Objects.toString(System.getenv("STAYNEST_MYSQL_TEST_PASSWORD"),""));
    }
    @Autowired UserProfileService service;
    @Autowired UserRepository users;
    @Autowired AuthService auth;
    @Autowired RefreshTokenRepository tokens;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager manager;
    @MockitoBean SecurityUtil security;
    TransactionTemplate tx;
    User actor,other;

    @BeforeEach void fixture() {
        tx=new TransactionTemplate(manager);jdbc.execute("DROP TRIGGER IF EXISTS profile_update_failure");
        tx.executeWithoutResult(state->{actor=create();other=create();
            var t=new RefreshToken();t.setUserId(actor.getId());t.setTokenHash(UUID.randomUUID().toString());
            t.setExpiresAt(LocalDateTime.now().plusHours(1));tokens.saveAndFlush(t);});
        when(security.getCurrentUserEmail()).thenReturn(actor.getEmail());authenticate();
    }
    @AfterEach void cleanup(){jdbc.execute("DROP TRIGGER IF EXISTS profile_update_failure");SecurityContextHolder.clearContext();}
    void authenticate(){SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
            actor.getEmail(),"unused",List.of(new SimpleGrantedAuthority("ROLE_GUEST"))));}
    User create(){var u=new User();u.setEmail(UUID.randomUUID()+"@example.test");u.setFullName("Original Name");
        u.setPasswordHash("unchanged-hash");u.setRole(User.UserRole.GUEST);return users.saveAndFlush(u);}
    String name(long id){return jdbc.queryForObject("SELECT full_name FROM users WHERE id=?",String.class,id);}

    @Test void persistsOnlyOwnNameAndAuthMeReadsCurrentName() {
        var result=service.update(new UpdateProfileRequest("  Nguyễn Văn An  "));
        assertEquals(actor.getId(),result.id());assertEquals("Nguyễn Văn An",result.fullName());
        assertEquals("Nguyễn Văn An",name(actor.getId()));assertEquals("Original Name",name(other.getId()));
        assertEquals("Nguyễn Văn An",auth.getMe(actor.getEmail()).fullName());
        assertEquals("GUEST",jdbc.queryForObject("SELECT role FROM users WHERE id=?",String.class,actor.getId()));
        assertEquals("ACTIVE",jdbc.queryForObject("SELECT status FROM users WHERE id=?",String.class,actor.getId()));
        assertEquals("unchanged-hash",jdbc.queryForObject("SELECT password_hash FROM users WHERE id=?",String.class,actor.getId()));
        assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM refresh_tokens WHERE user_id=? AND revoked=false",Integer.class,actor.getId()));
    }

    @Test void repeatedNameDoesNotDirtyTheUserRow() {
        service.update(new UpdateProfileRequest("New Name"));
        var before=jdbc.queryForObject("SELECT updated_at FROM users WHERE id=?",LocalDateTime.class,actor.getId());
        service.update(new UpdateProfileRequest("  New Name  "));
        assertEquals(before,jdbc.queryForObject("SELECT updated_at FROM users WHERE id=?",LocalDateTime.class,actor.getId()));
    }

    @Test void databaseFailureRollsBackNameAndTimestamp() {
        jdbc.execute("CREATE TRIGGER profile_update_failure BEFORE UPDATE ON users FOR EACH ROW "
                +"SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='isolated profile write failure'");
        assertThrows(RuntimeException.class,()->service.update(new UpdateProfileRequest("New Name")));
        assertEquals("Original Name",name(actor.getId()));
        assertNull(jdbc.queryForObject("SELECT updated_at FROM users WHERE id=?",LocalDateTime.class,actor.getId()));
    }

    @Test void adminLockCommittedWhileProfileWaitsPreventsProfileWrite() throws Exception {
        var locked=new CountDownLatch(1);var release=new CountDownLatch(1);var pool=Executors.newFixedThreadPool(2);
        try {
            var writer=pool.submit(()->{tx.executeWithoutResult(state->{
                var u=users.findById(actor.getId()).orElseThrow();u.setStatus(User.UserStatus.LOCKED);users.flush();locked.countDown();
                try{assertTrue(release.await(12,TimeUnit.SECONDS));}
                catch(InterruptedException ex){Thread.currentThread().interrupt();throw new AssertionError(ex);}
            });return true;});
            assertTrue(locked.await(5,TimeUnit.SECONDS));
            var profile=pool.submit(()->{authenticate();try{
                assertThrows(AccessDeniedException.class,()->service.update(new UpdateProfileRequest("Should Not Save")));return true;
            }finally{SecurityContextHolder.clearContext();}});
            long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(8);boolean waiting=false;
            while(System.nanoTime()<until){
                Long count=jdbc.queryForObject("SELECT COUNT(*) FROM performance_schema.data_lock_waits w "
                        +"JOIN performance_schema.data_locks l ON w.REQUESTING_ENGINE_LOCK_ID=l.ENGINE_LOCK_ID "
                        +"WHERE l.OBJECT_SCHEMA=DATABASE() AND l.OBJECT_NAME='users'",Long.class);
                if(count>0){waiting=true;break;}Thread.sleep(25);
            }
            assertTrue(waiting,"Expected actual MySQL User lock wait");assertFalse(profile.isDone());
            release.countDown();assertTrue(writer.get(15,TimeUnit.SECONDS));assertTrue(profile.get(15,TimeUnit.SECONDS));
            assertEquals("Original Name",name(actor.getId()));
            assertEquals("LOCKED",jdbc.queryForObject("SELECT status FROM users WHERE id=?",String.class,actor.getId()));
        }finally{release.countDown();pool.shutdownNow();assertTrue(pool.awaitTermination(5,TimeUnit.SECONDS));}
    }
}
