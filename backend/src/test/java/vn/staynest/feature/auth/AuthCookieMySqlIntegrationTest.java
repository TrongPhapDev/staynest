package vn.staynest.feature.auth;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.staynest.feature.user.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@org.springframework.test.annotation.DirtiesContext(classMode = org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={"server.address=127.0.0.1","spring.jpa.hibernate.ddl-auto=create-drop","spring.jpa.show-sql=false",
        "spring.sql.init.mode=never","app.seed-data=false","app.media.seed=false",
        "app.booking.expiry.enabled=false","app.payment.refund.enabled=false","app.auth.cookie.secure=true"})
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named="STAYNEST_MYSQL_TEST_URL",matches=".+")
class AuthCookieMySqlIntegrationTest {
    @DynamicPropertySource static void isolated(DynamicPropertyRegistry r) {
        String url=System.getenv("STAYNEST_MYSQL_TEST_URL");
        if(url==null || !url.matches("jdbc:mysql://127\\.0\\.0\\.1:[0-9]{4,5}/staynest_inventory_it(?:\\?.*)?")
                || url.contains(":3306/"))throw new IllegalStateException("Refusing non-isolated DB");
        r.add("spring.datasource.url",()->url);r.add("spring.datasource.username",()->"root");
        r.add("spring.datasource.password",()->Objects.toString(System.getenv("STAYNEST_MYSQL_TEST_PASSWORD"),""));
    }
    @org.springframework.boot.test.web.server.LocalServerPort int port;
    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder passwords;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager manager;
    User user;
    @BeforeEach void setup(){new TransactionTemplate(manager).executeWithoutResult(s->{
        var u=new User();u.setEmail(UUID.randomUUID()+"@example.test");u.setFullName("Cookie Test");
        u.setPasswordHash(passwords.encode("TestPass123!"));u.setRole(User.UserRole.GUEST);user=users.saveAndFlush(u);});}
    Cookie login() throws Exception {
        var result=mvc.perform(post("/api/v1/auth/guest/login").secure(true).contentType(MediaType.APPLICATION_JSON)
            .content("{\"email\":\""+user.getEmail()+"\",\"password\":\"TestPass123!\"}"))
            .andExpect(status().isOk()).andExpect(header().string(HttpHeaders.CACHE_CONTROL,"no-store"))
            .andExpect(jsonPath("$.data.accessToken").isNotEmpty()).andExpect(jsonPath("$.data.refreshToken").doesNotExist()).andReturn();
        assertTrue(result.getResponse().getHeader(HttpHeaders.SET_COOKIE).contains("Secure"));
        Cookie cookie=result.getResponse().getCookie("guest_refresh_token");flags(cookie,259200);return cookie;
    }
    void flags(Cookie cookie,int age){assertNotNull(cookie);assertTrue(cookie.getSecure());assertTrue(cookie.isHttpOnly());
        assertEquals("Lax",cookie.getAttribute("SameSite"));assertEquals("/",cookie.getPath());
        assertEquals(age,cookie.getMaxAge());assertNull(cookie.getDomain());}
    int active(){return jdbc.queryForObject("SELECT COUNT(*) FROM refresh_tokens WHERE user_id=? AND revoked=false",Integer.class,user.getId());}

    java.net.http.HttpResponse<String> send(java.net.http.HttpClient client,String path,String body,String raw) throws Exception {
        var request=java.net.http.HttpRequest.newBuilder(java.net.URI.create("http://127.0.0.1:"+port+"/api/v1/auth/guest/"+path))
                .timeout(java.time.Duration.ofSeconds(10)).header("Content-Type","application/json").header("Origin","http://localhost:3001");
        if(raw!=null)request.header("Cookie","guest_refresh_token="+raw);
        return client.send(request.POST(java.net.http.HttpRequest.BodyPublishers.ofString(body)).build(),
                java.net.http.HttpResponse.BodyHandlers.ofString());
    }
    String cookieHeader(java.net.http.HttpResponse<String> response,int age) {
        assertEquals(200,response.statusCode());assertEquals("no-store",response.headers().firstValue("Cache-Control").orElseThrow());
        String header=response.headers().allValues("Set-Cookie").stream().filter(h->h.startsWith("guest_refresh_token=")).findFirst().orElseThrow();
        String lower=header.toLowerCase(Locale.ROOT);
        assertTrue(lower.contains("samesite=lax"),"Real HTTP must emit SameSite=Lax");
        assertTrue(lower.contains("; secure"));assertTrue(lower.contains("; httponly"));
        var parsed=java.net.HttpCookie.parse(header).getFirst();
        assertEquals("/",parsed.getPath());assertNull(parsed.getDomain());
        if(age==0){assertTrue(lower.contains("expires="));assertTrue(parsed.hasExpired(),"Logout cookie must already be expired");}
        else assertTrue(java.util.regex.Pattern.compile("(?:^|;)\\s*max-age="+age+"(?:;|$)",
                java.util.regex.Pattern.CASE_INSENSITIVE).matcher(header).find(),"Wire Max-Age must match configured TTL");
        return parsed.getValue();
    }

    @Test void realTomcatHttpWireIncludesSameSiteOnSetAndClear() throws Exception {
        try(var client=java.net.http.HttpClient.newBuilder().connectTimeout(java.time.Duration.ofSeconds(5)).build()){
            var login=send(client,"login","{\"email\":\""+user.getEmail()+"\",\"password\":\"TestPass123!\"}",null);
            String old=cookieHeader(login,259200);assertFalse(old.isBlank());
            String rotated=cookieHeader(send(client,"refresh","",old),259200);assertNotEquals(old,rotated);
            assertEquals("",cookieHeader(send(client,"logout","",rotated),0));assertEquals(0,active());
        }
    }

    @Test void configuredSecureCookiePersistsAcrossLoginRefreshAndIdempotentLogout() throws Exception {
        Cookie old=login();assertEquals(1,active());
        var refreshed=mvc.perform(post("/api/v1/auth/guest/refresh").header("Origin","http://localhost:3001").secure(true).cookie(new Cookie("guest_refresh_token",old.getValue())))
            .andExpect(status().isOk()).andExpect(header().string(HttpHeaders.CACHE_CONTROL,"no-store")).andReturn();
        Cookie next=refreshed.getResponse().getCookie("guest_refresh_token");flags(next,259200);assertNotEquals(old.getValue(),next.getValue());
        assertEquals(1,active());
        for(int i=0;i<2;i++){
            var logout=mvc.perform(post("/api/v1/auth/guest/logout").header("Origin","http://localhost:3001").secure(true).cookie(new Cookie("guest_refresh_token",next.getValue())))
                .andExpect(status().isOk()).andExpect(header().string(HttpHeaders.CACHE_CONTROL,"no-store")).andReturn();
            Cookie cleared=logout.getResponse().getCookie("guest_refresh_token");flags(cleared,0);assertEquals("",cleared.getValue());
        }
        assertEquals(0,active());
    }

    @Test void logoutWithoutKnownCookieStillClearsWithTheConfiguredFlags() throws Exception {
        for(boolean supplied:List.of(false,true)){
            var request=post("/api/v1/auth/guest/logout").header("Origin","http://localhost:3001").secure(true);
            if(supplied)request.cookie(new Cookie("guest_refresh_token","unknown-token"));
            var result=mvc.perform(request).andExpect(status().isOk()).andReturn();
            flags(result.getResponse().getCookie("guest_refresh_token"),0);
        }
        assertEquals(0,active());
    }

    @Test void failedLoginOrRefreshDoesNotIssueSessionCookie() throws Exception {
        mvc.perform(post("/api/v1/auth/guest/login").secure(true).contentType(MediaType.APPLICATION_JSON)
            .content("{\"email\":\""+user.getEmail()+"\",\"password\":\"WrongPass123!\"}"))
            .andExpect(status().isUnauthorized()).andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));
        mvc.perform(post("/api/v1/auth/guest/refresh").header("Origin","http://localhost:3001").secure(true).cookie(new Cookie("guest_refresh_token","unknown-token")))
            .andExpect(status().isUnauthorized()).andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));
        assertEquals(0,active());
    }
}
