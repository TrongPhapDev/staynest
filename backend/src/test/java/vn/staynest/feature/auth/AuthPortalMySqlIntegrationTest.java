package vn.staynest.feature.auth;

import jakarta.servlet.http.Cookie;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.*;
import vn.staynest.feature.user.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@org.springframework.test.annotation.DirtiesContext(classMode = org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={
    "server.address=127.0.0.1","spring.jpa.hibernate.ddl-auto=create-drop","spring.jpa.show-sql=false",
    "spring.sql.init.mode=never","app.seed-data=false","app.media.seed=false",
    "app.booking.expiry.enabled=false","app.auth.cookie.secure=true"})
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named="STAYNEST_MYSQL_TEST_URL",matches=".+")
class AuthPortalMySqlIntegrationTest {
    @DynamicPropertySource static void isolated(DynamicPropertyRegistry registry) {
        String url=System.getenv("STAYNEST_MYSQL_TEST_URL");
        if(url==null || !url.matches("jdbc:mysql://127\\.0\\.0\\.1:[0-9]{4,5}/staynest_inventory_it(?:\\?.*)?") || url.contains(":3306/"))
            throw new IllegalStateException("Refusing non-isolated database");
        registry.add("spring.datasource.url",()->url);
        registry.add("spring.datasource.username",()->"root");
        registry.add("spring.datasource.password",()->Objects.toString(System.getenv("STAYNEST_MYSQL_TEST_PASSWORD"),""));
    }
    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired RefreshTokenRepository tokens;
    @Autowired PasswordEncoder passwords;
    @Autowired JdbcTemplate sql;
    @Autowired JwtDecoder decoder;
    final Map<AuthPortal,Long> ids=new EnumMap<>(AuthPortal.class);
    @BeforeEach void setup() {
        tokens.deleteAll(); users.deleteAll(); ids.clear();
        for(AuthPortal portal:AuthPortal.values()) {
            var user=new User();user.setEmail(email(portal));user.setFullName("Portal "+portal.name());
            user.setRole(portal.role());user.setPasswordHash(passwords.encode("TestPass123!"));
            ids.put(portal,users.saveAndFlush(user).getId());
        }
    }
    String email(AuthPortal portal){return portal.name().toLowerCase(Locale.ROOT)+"@portal-it.test";}
    String path(AuthPortal portal){return "/api/v1/auth/"+portal.name().toLowerCase(Locale.ROOT);}
    MvcResult login(AuthPortal portal) throws Exception {
        return mvc.perform(post(path(portal)+"/login").header("Origin","http://localhost:3001")
                .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\""+email(portal)+"\",\"password\":\"TestPass123!\"}"))
                .andExpect(status().isOk()).andReturn();
    }
    long active(AuthPortal portal){return sql.queryForObject("SELECT COUNT(*) FROM refresh_tokens WHERE user_id=? AND revoked=false",Long.class,ids.get(portal));}
    @Test void wrongPortalCredentialsNeverCreateDatabaseSession() throws Exception {
        for(AuthPortal portal:AuthPortal.values())for(AuthPortal account:AuthPortal.values()) {
            if(portal==account)continue;
            var result=mvc.perform(post(path(portal)+"/login").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"email\":\""+email(account)+"\",\"password\":\"TestPass123!\"}"))
                    .andExpect(status().isUnauthorized()).andReturn();
            assertEquals(0,result.getResponse().getCookies().length);
        }
        assertEquals(0,tokens.count());
    }
    @Test void allThreeSessionsCoexistWithRealSignedTokensAndScopedCookies() throws Exception {
        var allCookies=new ArrayList<Cookie>();
        for(AuthPortal portal:AuthPortal.values()) {
            var response=login(portal).getResponse();assertEquals(2,response.getCookies().length);
            var access=response.getCookie(portal.accessCookie());var refresh=response.getCookie(portal.refreshCookie());
            assertNotNull(access);assertNotNull(refresh);assertEquals(portal.name(),decoder.decode(access.getValue()).getClaimAsString("role"));
            for(Cookie cookie:response.getCookies()) {assertTrue(cookie.isHttpOnly());assertTrue(cookie.getSecure());assertEquals("Lax",cookie.getAttribute("SameSite"));assertEquals("/",cookie.getPath());allCookies.add(cookie);}
            assertEquals(1,active(portal));
        }
        long before=tokens.count();
        for(AuthPortal portal:AuthPortal.values()) mvc.perform(get(path(portal)+"/session").cookie(allCookies.toArray(Cookie[]::new)))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store"))
                .andExpect(jsonPath("$.data.role").value(portal.name()));
        assertEquals(before,tokens.count());
        assertEquals(3,sql.queryForObject("SELECT COUNT(DISTINCT family_id) FROM refresh_tokens",Long.class));
    }
    @Test void cookieMixupCannotRotateOrRevokeAnotherPortalSession() throws Exception {
        var guest=login(AuthPortal.GUEST).getResponse();var partner=login(AuthPortal.PARTNER).getResponse();
        var copied=new Cookie(AuthPortal.PARTNER.refreshCookie(),guest.getCookie(AuthPortal.GUEST.refreshCookie()).getValue());
        mvc.perform(post(path(AuthPortal.PARTNER)+"/refresh").header("Origin","http://localhost:3001").cookie(copied))
                .andExpect(status().isUnauthorized());
        mvc.perform(post(path(AuthPortal.PARTNER)+"/logout").header("Origin","http://localhost:3001").cookie(copied))
                .andExpect(status().isOk());
        assertEquals(1,active(AuthPortal.GUEST));assertEquals(1,active(AuthPortal.PARTNER));
        mvc.perform(get(path(AuthPortal.PARTNER)+"/session").cookie(partner.getCookies())).andExpect(status().isOk());
    }
    @Test void guestLogoutLeavesPartnerAndAdminUsableAndRefreshStaysInFamily() throws Exception {
        var allCookies=new ArrayList<Cookie>();
        for(AuthPortal portal:AuthPortal.values())allCookies.addAll(List.of(login(portal).getResponse().getCookies()));
        var result=mvc.perform(post(path(AuthPortal.GUEST)+"/logout").header("Origin","http://localhost:3001")
                .cookie(allCookies.toArray(Cookie[]::new))).andExpect(status().isOk()).andReturn();
        assertEquals(2,result.getResponse().getCookies().length);
        assertEquals(0,active(AuthPortal.GUEST));assertEquals(1,active(AuthPortal.PARTNER));assertEquals(1,active(AuthPortal.ADMIN));
        for(Cookie cookie:result.getResponse().getCookies())assertEquals(0,cookie.getMaxAge());
        String family=sql.queryForObject("SELECT family_id FROM refresh_tokens WHERE user_id=?",String.class,ids.get(AuthPortal.PARTNER));
        mvc.perform(post(path(AuthPortal.PARTNER)+"/refresh").header("Origin","http://localhost:3001").cookie(allCookies.toArray(Cookie[]::new)))
                .andExpect(status().isOk());
        assertEquals(1,active(AuthPortal.PARTNER));
        assertEquals(1,sql.queryForObject("SELECT COUNT(DISTINCT family_id) FROM refresh_tokens WHERE user_id=?",Long.class,ids.get(AuthPortal.PARTNER)));
        assertEquals(2,sql.queryForObject("SELECT COUNT(*) FROM refresh_tokens WHERE family_id=?",Long.class,family));
    }
    @Test void currentRoleChangeAndLockInvalidatePortalAccessWithoutMovingSession() throws Exception {
        var cookies=login(AuthPortal.GUEST).getResponse().getCookies();
        sql.update("UPDATE users SET role='PARTNER' WHERE id=?",ids.get(AuthPortal.GUEST));
        mvc.perform(get(path(AuthPortal.GUEST)+"/session").cookie(cookies)).andExpect(status().isUnauthorized());
        var refresh=Arrays.stream(cookies).filter(c->c.getName().equals(AuthPortal.GUEST.refreshCookie())).findFirst().orElseThrow();
        mvc.perform(post(path(AuthPortal.PARTNER)+"/refresh").header("Origin","http://localhost:3001")
                .cookie(new Cookie(AuthPortal.PARTNER.refreshCookie(),refresh.getValue()))).andExpect(status().isUnauthorized());
        sql.update("UPDATE users SET role='GUEST',status='LOCKED' WHERE id=?",ids.get(AuthPortal.GUEST));
        var access=Arrays.stream(cookies).filter(c->c.getName().equals(AuthPortal.GUEST.accessCookie())).findFirst().orElseThrow();
        mvc.perform(get(path(AuthPortal.GUEST)+"/me").header(HttpHeaders.AUTHORIZATION,"Bearer "+access.getValue()))
                .andExpect(status().isForbidden());
        assertEquals(1,active(AuthPortal.GUEST));
    }
}
