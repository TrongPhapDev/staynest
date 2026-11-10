package vn.staynest.feature.auth;

import jakarta.persistence.EntityManager;
import jakarta.servlet.http.Cookie;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.*;
import org.springframework.security.authentication.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import vn.staynest.feature.auth.dto.LoginRequest;
import vn.staynest.feature.user.*;
import vn.staynest.security.JwtConfig;
import vn.staynest.exception.InvalidRefreshTokenException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@ExtendWith(MockitoExtension.class)
class AuthPortalServiceTest {
    @Mock UserRepository users;
    @Mock RefreshTokenRepository tokens;
    @Mock PasswordEncoder passwords;
    @Mock AuthenticationManager manager;
    @Mock JwtEncoder encoder;
    @Mock JwtConfig config;
    @Mock EntityManager em;
    @Mock PlatformTransactionManager transactions;
    ValidatorFactory validation;
    AuthService service;
    User user;
    final Instant now = Instant.parse("2026-11-06T00:00:00Z");

    @BeforeEach void setup() {
        validation = Validation.buildDefaultValidatorFactory();
        user = new User(); user.setId(7L); user.setFullName("Portal User");
        user.setEmail("portal@example.test"); user.setRole(User.UserRole.GUEST);
        lenient().when(users.findAuthLockedByEmail(user.getEmail())).thenReturn(Optional.of(user));
        lenient().when(users.findById(7L)).thenReturn(Optional.of(user));
        lenient().when(users.findSnapshotById(7L)).thenReturn(Optional.of(user));
        lenient().when(users.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        lenient().when(config.getAccessTokenExpiration()).thenReturn(900000L);
        lenient().when(config.getRefreshTokenExpiration()).thenReturn(259200000L);
        lenient().when(transactions.getTransaction(any())).thenAnswer(call -> new SimpleTransactionStatus());
        lenient().when(encoder.encode(any())).thenReturn(Jwt.withTokenValue("signed-portal-token")
                .header("alg", "HS256").subject(user.getEmail()).build());
        service = new AuthService(users, tokens, passwords, manager, encoder, config, em,
                validation.getValidator(), true, transactions, Clock.fixed(now, ZoneOffset.UTC), "UTC");
    }
    @AfterEach void close() { validation.close(); }
    MockHttpServletRequest cookie(AuthPortal portal) {
        var request = new MockHttpServletRequest();
        request.setCookies(new Cookie(portal.refreshCookie(), "raw-refresh")); return request;
    }
    RefreshToken token(AuthPortal portal) {
        var token = new RefreshToken(); token.setUserId(7L);
        token.setFamilyId(portal.familyPrefix() + UUID.randomUUID()); token.setRevoked(false);
        token.stampUtc(now.minusSeconds(10), now.plusSeconds(600)); token.setId(9L); return token;
    }
    void probe(RefreshToken token) {
        when(tokens.findByTokenHash(anyString())).thenReturn(Optional.of(token));
        lenient().when(tokens.findLockedByTokenHash(anyString())).thenReturn(Optional.of(token));
    }

    @Test void loginSetsOnlyTwoOwnHttpOnlyCookiesAndRoleBoundFamily() {
        for (AuthPortal portal : AuthPortal.values()) {
            user.setRole(portal.role()); var response = new MockHttpServletResponse();
            service.loginForPortal(new LoginRequest(user.getEmail(), "TestPass123!"), response, portal);
            assertEquals(2, response.getCookies().length);
            assertNull(response.getCookie("refresh_token"));
            for (Cookie cookie : response.getCookies()) {
                assertTrue(cookie.isHttpOnly()); assertTrue(cookie.getSecure());
                assertEquals("Lax", cookie.getAttribute("SameSite")); assertEquals("/", cookie.getPath());
            }
            assertEquals(900, response.getCookie(portal.accessCookie()).getMaxAge());
            assertEquals(259200, response.getCookie(portal.refreshCookie()).getMaxAge());
            var saved = ArgumentCaptor.forClass(RefreshToken.class); verify(tokens).save(saved.capture());
            assertTrue(saved.getValue().getFamilyId().startsWith(portal.familyPrefix()));
            assertNotEquals(response.getCookie(portal.refreshCookie()).getValue(), saved.getValue().getTokenHash());
            clearInvocations(tokens);
        }
    }
    @Test void everyWrongRoleLoginFailsBeforeTokenOrCookieCreation() {
        for (AuthPortal portal : AuthPortal.values()) for (User.UserRole role : User.UserRole.values()) {
            if (role == portal.role()) continue;
            user.setRole(role); var response = new MockHttpServletResponse();
            assertThrows(BadCredentialsException.class, () -> service.loginForPortal(
                    new LoginRequest(user.getEmail(), "TestPass123!"), response, portal));
            assertEquals(0, response.getCookies().length);
        }
        verify(tokens, never()).save(any()); verifyNoInteractions(encoder);
    }
    @Test void sessionReadUsesSnapshotAndDoesNotRotateOrRevoke() {
        var token = token(AuthPortal.GUEST); probe(token);
        assertEquals("GUEST", service.sessionForPortal(cookie(AuthPortal.GUEST), AuthPortal.GUEST).role());
        assertFalse(token.getRevoked()); verify(tokens, never()).save(any());
        verify(tokens, never()).findLockedByTokenHash(anyString()); verify(users, never()).findById(anyLong());
    }
    @Test void copiedCookieFromDifferentPortalFamilyCannotAuthenticateOrRefresh() {
        var token = token(AuthPortal.PARTNER); probe(token);
        assertThrows(InvalidRefreshTokenException.class, () -> service.sessionForPortal(cookie(AuthPortal.GUEST), AuthPortal.GUEST));
        assertThrows(InvalidRefreshTokenException.class, () -> service.refreshForPortal(cookie(AuthPortal.GUEST), new MockHttpServletResponse(), AuthPortal.GUEST));
        assertFalse(token.getRevoked()); verify(tokens, never()).save(any()); verifyNoInteractions(encoder);
    }
    @Test void sessionRejectsRevokedExpiredLockedAndRoleChangedAccounts() {
        var token = token(AuthPortal.GUEST); probe(token);
        token.setRevoked(true);
        assertThrows(InvalidRefreshTokenException.class, () -> service.sessionForPortal(cookie(AuthPortal.GUEST), AuthPortal.GUEST));
        token.setRevoked(false); token.setExpiresAt(LocalDateTime.ofInstant(now, ZoneOffset.UTC));
        assertThrows(InvalidRefreshTokenException.class, () -> service.sessionForPortal(cookie(AuthPortal.GUEST), AuthPortal.GUEST));
        token.setExpiresAt(LocalDateTime.ofInstant(now.plusSeconds(60), ZoneOffset.UTC)); user.setStatus(User.UserStatus.LOCKED);
        assertThrows(InvalidRefreshTokenException.class, () -> service.sessionForPortal(cookie(AuthPortal.GUEST), AuthPortal.GUEST));
        user.setStatus(User.UserStatus.ACTIVE); user.setRole(User.UserRole.PARTNER);
        assertThrows(InvalidRefreshTokenException.class, () -> service.sessionForPortal(cookie(AuthPortal.GUEST), AuthPortal.GUEST));
        verify(tokens, never()).save(any());
    }
    @Test void refreshPreservesFamilyAndOnlyWritesOwnCookies() {
        var token = token(AuthPortal.GUEST); probe(token); var response = new MockHttpServletResponse();
        service.refreshForPortal(cookie(AuthPortal.GUEST), response, AuthPortal.GUEST);
        assertTrue(token.getRevoked()); assertEquals(2, response.getCookies().length);
        assertNull(response.getCookie(AuthPortal.PARTNER.refreshCookie()));
        var saved = ArgumentCaptor.forClass(RefreshToken.class); verify(tokens, times(2)).save(saved.capture());
        assertEquals(token.getFamilyId(), saved.getAllValues().get(1).getFamilyId());
    }
    @Test void logoutRevokesOnlyMatchingFamilyAndClearsOnlyOwnCookies() {
        var token = token(AuthPortal.GUEST); probe(token);
        when(tokens.findAllByUserIdAndFamilyIdAndRevokedFalseOrderByIdAsc(7L, token.getFamilyId())).thenReturn(List.of(token));
        var response = new MockHttpServletResponse(); service.logoutForPortal(cookie(AuthPortal.GUEST), response, AuthPortal.GUEST);
        assertTrue(token.getRevoked()); assertEquals(2, response.getCookies().length);
        for (Cookie cookie : response.getCookies()) { assertEquals(0, cookie.getMaxAge()); assertEquals("", cookie.getValue()); }
        verify(tokens).findAllByUserIdAndFamilyIdAndRevokedFalseOrderByIdAsc(7L, token.getFamilyId());
    }
    @Test void logoutWithCookieMixupDoesNotRevokeOtherPortalFamily() {
        var token = token(AuthPortal.PARTNER); probe(token);
        service.logoutForPortal(cookie(AuthPortal.GUEST), new MockHttpServletResponse(), AuthPortal.GUEST);
        assertFalse(token.getRevoked()); verify(tokens, never()).save(any());
        verify(tokens, never()).findAllByUserIdAndFamilyIdAndRevokedFalseOrderByIdAsc(anyLong(), anyString());
    }
    @Test void meUsesLiveRoleAndStatus() {
        assertEquals("GUEST", service.getMeForPortal(user.getEmail(), AuthPortal.GUEST).role());
        assertThrows(org.springframework.security.access.AccessDeniedException.class, () -> service.getMeForPortal(user.getEmail(), AuthPortal.ADMIN));
        user.setStatus(User.UserStatus.LOCKED);
        assertThrows(org.springframework.security.access.AccessDeniedException.class, () -> service.getMeForPortal(user.getEmail(), AuthPortal.GUEST));
    }
    @Test void absentPortalCookieDoesNotFallBackToOtherRoleOrLegacyCookie() {
        var request = new MockHttpServletRequest(); request.setCookies(new Cookie("refresh_token", "old"),new Cookie("admin_refresh_token", "admin"));
        assertThrows(InvalidRefreshTokenException.class, () -> service.refreshForPortal(request, new MockHttpServletResponse(), AuthPortal.GUEST));
        assertThrows(InvalidRefreshTokenException.class, () -> service.sessionForPortal(request, AuthPortal.GUEST));
        verifyNoInteractions(tokens);
    }
}
