package vn.staynest.feature.auth;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.staynest.exception.*;
import vn.staynest.feature.auth.dto.*;
import vn.staynest.feature.user.*;
import vn.staynest.feature.user.dto.CreateUserRequest;
import vn.staynest.support.JdbcTestHooks;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

@org.springframework.test.annotation.DirtiesContext(classMode = org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
@SpringBootTest(properties={"spring.jpa.hibernate.ddl-auto=create-drop","spring.jpa.show-sql=false",
        "spring.sql.init.mode=never","app.seed-data=false","app.media.seed=false",
        "app.booking.expiry.enabled=false","app.payment.refund.enabled=false"})
@Import(JdbcTestHooks.class)
@EnabledIfEnvironmentVariable(named="STAYNEST_MYSQL_TEST_URL",matches=".+")
class AuthCredentialsMySqlIntegrationTest {
    @DynamicPropertySource static void isolated(DynamicPropertyRegistry r) {
        String url=System.getenv("STAYNEST_MYSQL_TEST_URL");
        if(url==null || !url.matches("jdbc:mysql://127\\.0\\.0\\.1:[0-9]{4,5}/staynest_inventory_it(?:\\?.*)?")
                || url.contains(":3306/"))throw new IllegalStateException("Refusing non-isolated DB");
        r.add("spring.datasource.url",()->url);r.add("spring.datasource.username",()->"root");
        r.add("spring.datasource.password",()->Objects.toString(System.getenv("STAYNEST_MYSQL_TEST_PASSWORD"),""));
    }
    @Autowired AuthService auth;
    @Autowired UserAdminService adminService;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder passwords;
    @Autowired JwtDecoder decoder;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager manager;
    TransactionTemplate tx;
    String email;
    User admin;

    @BeforeEach void setup(){tx=new TransactionTemplate(manager);jdbc.execute("DROP TRIGGER IF EXISTS register_insert_failure");
        email=UUID.randomUUID()+"@example.test";
        tx.executeWithoutResult(s->{var u=new User();u.setEmail(UUID.randomUUID()+"@example.test");u.setFullName("Test Admin");
            u.setPasswordHash(passwords.encode("AdminPass123!"));u.setRole(User.UserRole.ADMIN);admin=users.saveAndFlush(u);});}
    @AfterEach void cleanup(){jdbc.execute("DROP TRIGGER IF EXISTS register_insert_failure");JdbcTestHooks.BEFORE_USER_INSERT.remove();
        SecurityContextHolder.clearContext();}
    RegisterRequest input(){return new RegisterRequest("  New Guest  ","  "+email.toUpperCase(Locale.ROOT)+"  ","TestPass123!");}
    long count(){return jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE email=?",Long.class,email);}
    String hash(long id){return jdbc.queryForObject("SELECT password_hash FROM users WHERE id=?",String.class,id);}
    void authenticateAdmin(){SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
        admin.getEmail(),"unused",List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));}

    @Test void registersGuestWithHashAndLogsInUsingUppercaseEmailAndSpaces() {
        var created=auth.register(input());assertEquals(email,created.email());assertEquals("New Guest",created.fullName());
        assertEquals("GUEST",created.role());assertTrue(passwords.matches("TestPass123!",hash(created.id())));
        assertNotEquals("TestPass123!",hash(created.id()));
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM refresh_tokens WHERE user_id=?",Integer.class,created.id()));
        var response=new MockHttpServletResponse();
        var login=auth.login(new LoginRequest("  "+email.toUpperCase(Locale.ROOT)+"  ","TestPass123!"),response);
        assertEquals(created.id(),login.user().id());assertEquals(email,decoder.decode(login.accessToken()).getSubject());
        assertNotNull(response.getCookie("refresh_token"));
    }

    @Test void utf8PasswordAt72ByteBoundaryRetainsTrailingSpaces() {
        String raw="é".repeat(35)+"  ";var created=auth.register(new RegisterRequest("Unicode Guest",email,raw));
        assertTrue(passwords.matches(raw,hash(created.id())));assertFalse(passwords.matches("é".repeat(35)+" x",hash(created.id())));
        assertEquals(created.id(),auth.login(new LoginRequest(email,raw),new MockHttpServletResponse()).user().id());
    }

    @Test void twoPublicRegistrationsThatPassExistsTogetherHaveOneWinner() throws Exception {
        race(false);
    }

    @Test void publicRegisterAndAdminCreateShareTheSameUniqueEmailProtection() throws Exception {
        race(true);
    }

    void race(boolean mixed) throws Exception {
        var barrier=new CyclicBarrier(2);var arrived=new AtomicInteger();var pool=Executors.newFixedThreadPool(2);
        try {
            var tasks=new ArrayList<Future<String>>();
            for(int index=0;index<2;index++){final boolean asAdmin=mixed && index==1;
                tasks.add(pool.submit(()->{
                    if(asAdmin)authenticateAdmin();
                    JdbcTestHooks.BEFORE_USER_INSERT.set(()->{arrived.incrementAndGet();try{barrier.await(10,TimeUnit.SECONDS);}
                        catch(Exception ex){throw new AssertionError(ex);}});
                    try {
                        if(asAdmin)return adminService.create(new CreateUserRequest(email,"Admin Created","OtherPass123!",User.UserRole.ADMIN)).role().name();
                        return auth.register(input()).role();
                    }catch(DuplicateResourceException expected){return null;}
                    finally{JdbcTestHooks.BEFORE_USER_INSERT.remove();SecurityContextHolder.clearContext();}}));
            }
            var winners=new ArrayList<String>();for(var task:tasks){var result=task.get(20,TimeUnit.SECONDS);if(result!=null)winners.add(result);}
            assertEquals(2,arrived.get());assertEquals(1,winners.size());assertEquals(1,count());
            assertEquals(winners.getFirst(),jdbc.queryForObject("SELECT role FROM users WHERE email=?",String.class,email));
            assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM refresh_tokens t JOIN users u ON t.user_id=u.id WHERE u.email=?",Integer.class,email));
        }finally{pool.shutdownNow();assertTrue(pool.awaitTermination(5,TimeUnit.SECONDS));}
    }

    @Test void insertFailureRollsBackRegistrationWithoutSession() {
        long before=jdbc.queryForObject("SELECT COUNT(*) FROM users",Long.class);
        jdbc.execute("CREATE TRIGGER register_insert_failure BEFORE INSERT ON users FOR EACH ROW "
            +"SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='isolated register insert failure'");
        assertThrows(RuntimeException.class,()->auth.register(input()));assertEquals(0,count());
        assertEquals(before,jdbc.queryForObject("SELECT COUNT(*) FROM users",Long.class));
    }

    @Test void existingAdminAccountCannotBeOverwrittenByPublicRegister() {
        assertThrows(DuplicateResourceException.class,()->auth.register(new RegisterRequest("Attacker",admin.getEmail(),"OtherPass123!")));
        assertEquals("ADMIN",jdbc.queryForObject("SELECT role FROM users WHERE id=?",String.class,admin.getId()));
        assertTrue(passwords.matches("AdminPass123!",hash(admin.getId())));
    }

    @Test void invalidUtf8PasswordIsRejectedBeforePersist() {
        assertThrows(InvalidRequestException.class,()->auth.register(new RegisterRequest("New Guest",email,"é".repeat(37))));
        assertEquals(0,count());
    }

    @Test void legacyShortPasswordCanStillBeAuthenticated() {
        final User[] legacy=new User[1];
        tx.executeWithoutResult(s->{var u=new User();u.setEmail(email);u.setFullName("Legacy Guest");
            u.setPasswordHash(passwords.encode("abc"));u.setRole(User.UserRole.GUEST);legacy[0]=users.saveAndFlush(u);});
        assertEquals(legacy[0].getId(),auth.login(new LoginRequest(" "+email.toUpperCase(Locale.ROOT)+" ","abc"),new MockHttpServletResponse()).user().id());
    }
}
