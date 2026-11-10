package vn.staynest.feature.auth;

import jakarta.persistence.EntityManager;
import jakarta.servlet.http.Cookie;
import jakarta.validation.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.*;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.*;
import vn.staynest.feature.auth.dto.LoginRequest;
import vn.staynest.feature.user.*;
import vn.staynest.security.JwtConfig;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@ExtendWith(MockitoExtension.class)
class AuthCookieTest {
    @Mock UserRepository users;
    @Mock RefreshTokenRepository tokens;
    @Mock PasswordEncoder passwords;
    @Mock AuthenticationManager manager;
    @Mock JwtEncoder encoder;
    @Mock JwtConfig config;
    @Mock EntityManager em;
    @Mock org.springframework.transaction.PlatformTransactionManager transactionManager;
    ValidatorFactory factory;
    User user;
    @BeforeEach void setup(){lenient().when(transactionManager.getTransaction(any())).thenAnswer(c -> new org.springframework.transaction.support.SimpleTransactionStatus());factory=Validation.buildDefaultValidatorFactory();user=new User();
        user.setId(1L);user.setEmail("cookie@example.test");user.setFullName("Cookie User");user.setRole(User.UserRole.GUEST);
        when(users.findAuthLockedByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(config.getAccessTokenExpiration()).thenReturn(900000L);when(config.getRefreshTokenExpiration()).thenReturn(259200000L);
        when(encoder.encode(any())).thenReturn(Jwt.withTokenValue("test-signed-token").header("alg","HS256").subject(user.getEmail()).build());}
    @AfterEach void cleanup(){factory.close();}
    AuthService service(boolean secure){return new AuthService(users,tokens,passwords,manager,encoder,config,em,factory.getValidator(),secure,transactionManager,java.time.Clock.systemUTC(),"");}
    MockHttpServletRequest request(String raw){var req=new MockHttpServletRequest();req.setCookies(new Cookie("refresh_token",raw));return req;}
    void flags(Cookie cookie,boolean secure,int age){assertNotNull(cookie);assertEquals("refresh_token",cookie.getName());
        assertTrue(cookie.isHttpOnly());assertEquals(secure,cookie.getSecure());assertEquals("Lax",cookie.getAttribute("SameSite"));
        assertEquals("/api/v1/auth",cookie.getPath());assertEquals(age,cookie.getMaxAge());assertNull(cookie.getDomain());}

    @Test void loginSetsSecureAccordingToEnvironmentWithSameSiteAndSharedTtl() {
        for(boolean secure:List.of(false,true)){
            var response=new MockHttpServletResponse();var result=service(secure).login(new LoginRequest(user.getEmail(),"TestPass123!"),response);
            flags(response.getCookie("refresh_token"),secure,259200);assertEquals(900,result.expiresIn());
            assertEquals(32,Base64.getUrlDecoder().decode(response.getCookie("refresh_token").getValue()).length);
            assertEquals("test-signed-token",result.accessToken());
        }
    }

    @Test void logoutClearsExactlyTheSameCookieAttributesInBothEnvironments() {
        for(boolean secure:List.of(false,true)){
            var service=service(secure);var login=new MockHttpServletResponse();service.login(new LoginRequest(user.getEmail(),"TestPass123!"),login);
            String raw=login.getCookie("refresh_token").getValue();var old=new RefreshToken();old.setUserId(1L);old.setFamilyId("family-cookie");
            when(tokens.findByTokenHash(anyString())).thenReturn(Optional.of(old));
            when(users.findById(1L)).thenReturn(Optional.of(user));
            when(tokens.findLockedByTokenHash(anyString())).thenReturn(Optional.of(old));
            when(tokens.findAllByUserIdAndFamilyIdAndRevokedFalseOrderByIdAsc(1L,"family-cookie")).thenReturn(List.of(old));
            var response=new MockHttpServletResponse();service.logout(request(raw),response);
            flags(response.getCookie("refresh_token"),secure,0);assertEquals("",response.getCookie("refresh_token").getValue());
            assertTrue(old.getRevoked());
        }
    }

    @Test void refreshUsesTheSameFlagsAndRotatesCookieValue() {
        when(users.findById(1L)).thenReturn(Optional.of(user));
        for(boolean secure:List.of(false,true)){
            var service=service(secure);var login=new MockHttpServletResponse();service.login(new LoginRequest(user.getEmail(),"TestPass123!"),login);
            var old=new RefreshToken();old.setUserId(1L);old.setFamilyId("family-cookie");old.setExpiresAt(java.time.LocalDateTime.now().plusHours(1));
            when(tokens.findByTokenHash(anyString())).thenReturn(Optional.of(old));
            when(tokens.findLockedByTokenHash(anyString())).thenReturn(Optional.of(old));
            String raw=login.getCookie("refresh_token").getValue();var response=new MockHttpServletResponse();service.refresh(request(raw),response);
            flags(response.getCookie("refresh_token"),secure,259200);assertNotEquals(raw,response.getCookie("refresh_token").getValue());
            assertTrue(old.getRevoked());
        }
    }
}
