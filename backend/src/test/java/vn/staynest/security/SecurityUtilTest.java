package vn.staynest.security;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.*;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

@ExtendWith(MockitoExtension.class)
class SecurityUtilTest {
    SecurityUtil util = new SecurityUtil();

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    void jwt(Object id, String role) {
        var builder = Jwt.withTokenValue("test").header("alg", "HS256").subject("test@example.com");
        if (id != null) builder.claim("userId", id);
        if (role != null) builder.claim("role", role);
        SecurityContextHolder.getContext()
                .setAuthentication(
                        new JwtAuthenticationToken(
                                builder.build(),
                                java.util.List.of(new SimpleGrantedAuthority("ROLE_GUEST"))));
    }

    @Test
    void jwtNumericClaimIsConvertedSafely() {
        jwt(12, "GUEST");
        assertEquals(12L, util.getCurrentUserId());
        assertEquals("test@example.com", util.getCurrentUserEmail());
        assertEquals("GUEST", util.getCurrentUserRole());
    }

    @Test
    void missingAuthenticationIsAuthFailure() {
        assertThrows(BadCredentialsException.class, util::getCurrentUserEmail);
    }

    @Test
    void anonymousCannotBecomeAUser() {
        SecurityContextHolder.getContext()
                .setAuthentication(
                        new AnonymousAuthenticationToken(
                                "test",
                                "anonymousUser",
                                java.util.List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS"))));
        assertThrows(BadCredentialsException.class, util::getCurrentUserEmail);
    }

    @Test
    void invalidIdsNeverBecome404OrOverflow() {
        for (Object id :
                java.util.List.of(
                        "0",
                        "-1",
                        "1.5",
                        "999999999999999999999",
                        new java.math.BigDecimal("1.2"))) {
            jwt(id, "GUEST");
            assertThrows(BadCredentialsException.class, util::getCurrentUserId);
        }
        jwt(null, "GUEST");
        assertThrows(BadCredentialsException.class, util::getCurrentUserId);
    }

    @Test
    void unknownRoleIsRejected() {
        jwt(1, "SUPERUSER");
        assertThrows(BadCredentialsException.class, util::getCurrentUserRole);
    }

    @Test
    void internalAuthenticatedPrincipalStillWorksForEmailOnly() {
        SecurityContextHolder.getContext()
                .setAuthentication(
                        UsernamePasswordAuthenticationToken.authenticated(
                                "test@example.com", "test", java.util.List.of()));
        assertEquals("test@example.com", util.getCurrentUserEmail());
        assertThrows(BadCredentialsException.class, util::getCurrentUserId);
    }
}
