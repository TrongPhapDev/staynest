package vn.staynest.feature.user;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.staynest.feature.auth.*;
import vn.staynest.feature.auth.dto.LoginRequest;
import vn.staynest.feature.user.dto.*;
import vn.staynest.exception.DuplicateResourceException;
import vn.staynest.support.JdbcTestHooks;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

@org.springframework.test.annotation.DirtiesContext(classMode = org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
@SpringBootTest(properties={"spring.jpa.hibernate.ddl-auto=create-drop","spring.jpa.show-sql=false",
        "spring.sql.init.mode=never","app.seed-data=false","app.media.seed=false",
        "app.booking.expiry.enabled=false","app.payment.refund.enabled=false"})
@Import(JdbcTestHooks.class)
@EnabledIfEnvironmentVariable(named="STAYNEST_MYSQL_TEST_URL",matches=".+")
class UserAdminCreateMySqlIntegrationTest {
    @DynamicPropertySource static void isolated(DynamicPropertyRegistry r) {
        String url=System.getenv("STAYNEST_MYSQL_TEST_URL");
        if(url==null || !url.matches("jdbc:mysql://127\\.0\\.0\\.1:[0-9]{4,5}/staynest_inventory_it(?:\\?.*)?")
                || url.contains(":3306/"))throw new IllegalStateException("Refusing non-isolated DB");
        r.add("spring.datasource.url",()->url);r.add("spring.datasource.username",()->"root");
        r.add("spring.datasource.password",()->Objects.toString(System.getenv("STAYNEST_MYSQL_TEST_PASSWORD"),""));
    }
    @Autowired UserAdminService service;
    @Autowired UserRepository users;
    @Autowired AuthService auth;
    @Autowired PasswordEncoder passwords;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager manager;
    TransactionTemplate tx;
    User admin,second;
    String email;

    @BeforeEach void setup(){tx=new TransactionTemplate(manager);
        jdbc.execute("DROP TRIGGER IF EXISTS admin_create_failure");
        tx.executeWithoutResult(s->{admin=createAdmin();second=createAdmin();});
        email=UUID.randomUUID()+"@example.test";authenticate(admin);}
    @AfterEach void cleanup(){jdbc.execute("DROP TRIGGER IF EXISTS admin_create_failure");
        JdbcTestHooks.BEFORE_USER_INSERT.remove();SecurityContextHolder.clearContext();}
    User createAdmin(){var u=new User();u.setEmail(UUID.randomUUID()+"@example.test");u.setFullName("Test Admin");
        u.setPasswordHash(passwords.encode("AdminPass123!"));u.setRole(User.UserRole.ADMIN);return users.saveAndFlush(u);}
    void authenticate(User u){SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
        u.getEmail(),"unused",List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));}
    CreateUserRequest input(){return new CreateUserRequest("  "+email.toUpperCase(Locale.ROOT)+"  ","  New User  ","TestPass123!",null);}
    long count(){return jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE email=?",Long.class,email);}

    @Test void createsBcryptAccountThatCanLoginAndDoesNotIssueTokensDuringCreate() {
        var result=service.create(input());assertEquals(email,result.email());assertEquals("New User",result.fullName());
        assertEquals(User.UserRole.GUEST,result.role());assertEquals(User.UserStatus.ACTIVE,result.status());
        var hash=jdbc.queryForObject("SELECT password_hash FROM users WHERE id=?",String.class,result.id());
        assertNotEquals("TestPass123!",hash);assertTrue(passwords.matches("TestPass123!",hash));
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM refresh_tokens WHERE user_id=?",Integer.class,result.id()));
        var response=new MockHttpServletResponse();var login=auth.login(new LoginRequest(email,"TestPass123!"),response);
        assertEquals(result.id(),login.user().id());assertNotNull(response.getCookie("refresh_token"));
    }

    @Test void unicodePasswordAt72BytesPreservesTrailingSpacesAndCanLogin() {
        String raw="é".repeat(35)+"  ";assertEquals(72,raw.getBytes(java.nio.charset.StandardCharsets.UTF_8).length);
        var result=service.create(new CreateUserRequest(email,"Unicode Account",raw,null));
        String hash=jdbc.queryForObject("SELECT password_hash FROM users WHERE id=?",String.class,result.id());
        assertTrue(passwords.matches(raw,hash));assertFalse(passwords.matches("é".repeat(35)+" x",hash));
        var login=auth.login(new LoginRequest(email,raw),new MockHttpServletResponse());
        assertEquals(result.id(),login.user().id());
    }

    @Test void duplicateCanonicalEmailReturns409AndKeepsOriginalPassword() {
        var first=service.create(input());
        assertThrows(DuplicateResourceException.class,()->service.create(new CreateUserRequest(email,"Other Name","OtherPass123!",User.UserRole.ADMIN)));
        assertEquals(1,count());
        assertEquals("New User",jdbc.queryForObject("SELECT full_name FROM users WHERE id=?",String.class,first.id()));
        assertTrue(passwords.matches("TestPass123!",jdbc.queryForObject("SELECT password_hash FROM users WHERE id=?",String.class,first.id())));
    }

    @Test void twoAdminsPassExistsTogetherButOnlyOneUniqueInsertWins() throws Exception {
        var barrier=new CyclicBarrier(2);var rendezvous=new java.util.concurrent.atomic.AtomicInteger();var pool=Executors.newFixedThreadPool(2);
        try {
            var futures=new ArrayList<Future<Boolean>>();
            for(User actor:List.of(admin,second))futures.add(pool.submit(()->{authenticate(actor);
                JdbcTestHooks.BEFORE_USER_INSERT.set(()->{rendezvous.incrementAndGet();try{barrier.await(10,TimeUnit.SECONDS);}
                    catch(Exception ex){throw new AssertionError(ex);}});
                try {service.create(input());return true;}
                catch(DuplicateResourceException expected){return false;}
                finally{JdbcTestHooks.BEFORE_USER_INSERT.remove();SecurityContextHolder.clearContext();}}));
            int won=0;for(var f:futures)if(f.get(20,TimeUnit.SECONDS))won++;
            assertEquals(2,rendezvous.get(),"Both requests must pass exists before INSERT");
            assertEquals(1,won);assertEquals(1,count());
            assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM refresh_tokens t JOIN users u ON t.user_id=u.id WHERE u.email=?",Integer.class,email));
        }finally{pool.shutdownNow();assertTrue(pool.awaitTermination(5,TimeUnit.SECONDS));}
    }

    @Test void failedInsertRollsBackWithoutPartialUserOrToken() {
        long before=jdbc.queryForObject("SELECT COUNT(*) FROM users",Long.class);
        jdbc.execute("CREATE TRIGGER admin_create_failure BEFORE INSERT ON users FOR EACH ROW "
                +"SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='isolated insert failure'");
        assertThrows(RuntimeException.class,()->service.create(input()));
        assertEquals(0,count());assertEquals(before,jdbc.queryForObject("SELECT COUNT(*) FROM users",Long.class));
    }

    @Test void adminLockedWhileCreateWaitsCannotInsertNewAccount() throws Exception {
        var locked=new CountDownLatch(1);var release=new CountDownLatch(1);var pool=Executors.newFixedThreadPool(2);
        try {
            var writer=pool.submit(()->{tx.executeWithoutResult(state->{
                var u=users.findById(admin.getId()).orElseThrow();u.setStatus(User.UserStatus.LOCKED);users.flush();locked.countDown();
                try{assertTrue(release.await(12,TimeUnit.SECONDS));}catch(InterruptedException ex){Thread.currentThread().interrupt();throw new AssertionError(ex);}
            });return true;});
            assertTrue(locked.await(5,TimeUnit.SECONDS));
            var creator=pool.submit(()->{authenticate(admin);try{
                assertThrows(AccessDeniedException.class,()->service.create(input()));return true;
            }finally{SecurityContextHolder.clearContext();}});
            long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(8);boolean waiting=false;
            while(System.nanoTime()<until){
                Long waits=jdbc.queryForObject("SELECT COUNT(*) FROM performance_schema.data_lock_waits w "
                    +"JOIN performance_schema.data_locks l ON w.REQUESTING_ENGINE_LOCK_ID=l.ENGINE_LOCK_ID "
                    +"WHERE l.OBJECT_SCHEMA=DATABASE() AND l.OBJECT_NAME='users'",Long.class);
                if(waits>0){waiting=true;break;}Thread.sleep(25);
            }
            assertTrue(waiting,"Expected real Admin User lock wait");assertFalse(creator.isDone());
            release.countDown();assertTrue(writer.get(15,TimeUnit.SECONDS));assertTrue(creator.get(15,TimeUnit.SECONDS));assertEquals(0,count());
        }finally{release.countDown();pool.shutdownNow();assertTrue(pool.awaitTermination(5,TimeUnit.SECONDS));}
    }
}
