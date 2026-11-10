package vn.staynest.feature.auth;

import vn.staynest.feature.auth.guest.GuestAuthController;
import vn.staynest.feature.auth.partner.PartnerAuthController;
import vn.staynest.feature.auth.admin.AdminAuthController;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import vn.staynest.exception.InvalidRefreshTokenException;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import vn.staynest.config.UploadProperties;
import vn.staynest.exception.GlobalExceptionHandler;
import vn.staynest.feature.auth.dto.AuthUserResponse;
import vn.staynest.feature.auth.dto.LoginRequest;
import vn.staynest.feature.auth.dto.LoginResponse;
import vn.staynest.security.SecurityConfig;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({GuestAuthController.class, PartnerAuthController.class, AdminAuthController.class})
@Import({ SecurityConfig.class, GlobalExceptionHandler.class, UploadProperties.class })
class AuthControllerHttpTest {
    private static final String EMAIL = "test@example.com";
    private static final String LOGIN_JSON = """
            {"email":"test@example.com","password":"password123"}
            """;

    @Autowired
    MockMvc mockMvc;
    @MockitoBean
    AuthService authService;
    @MockitoBean
    JwtDecoder jwtDecoder;
    @MockitoBean
    AuthenticationManager authenticationManager;

    private AuthUserResponse user() {
        return new AuthUserResponse(1L, "Test User", EMAIL, "GUEST", null);
    }

    private Jwt jwt(String token, String role) {
        return Jwt.withTokenValue(token).header("alg", "HS256")
                .subject(EMAIL).claim("role", role).build();
    }

    @Test
    void login_validRequest_returns200AndSafeResponse() throws Exception {
        when(authService.loginForPortal(any(LoginRequest.class), any(HttpServletResponse.class), eq(vn.staynest.feature.auth.AuthPortal.GUEST)))
                .thenReturn(new LoginResponse("test-access-token", 900L, user()));

        mockMvc.perform(post("/api/v1/auth/guest/login")
                .contentType(MediaType.APPLICATION_JSON).content(LOGIN_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statusCode").value(200))
                .andExpect(jsonPath("$.data.accessToken").value("test-access-token"))
                .andExpect(jsonPath("$.data.expiresIn").value(900))
                .andExpect(jsonPath("$.data.user.email").value(EMAIL))
                .andExpect(jsonPath("$.data.refreshToken").doesNotExist());

        verify(authService).loginForPortal(eq(new LoginRequest(EMAIL, "password123")),
                any(HttpServletResponse.class), eq(vn.staynest.feature.auth.AuthPortal.GUEST));
    }

    @Test
    void loginLockedAccountIs401WithSafeMessageAndNoCookie() throws Exception {
        when(authService.loginForPortal(any(), any(), eq(vn.staynest.feature.auth.AuthPortal.GUEST)))
                .thenThrow(new org.springframework.security.authentication.LockedException("internal status detail"));
        mockMvc.perform(post("/api/v1/auth/guest/login").contentType(MediaType.APPLICATION_JSON).content(LOGIN_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Thông tin đăng nhập không hợp lệ"))
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));
    }

    @Test
    void login_badCredentials_returns401() throws Exception {
        when(authService.loginForPortal(any(LoginRequest.class), any(HttpServletResponse.class), eq(vn.staynest.feature.auth.AuthPortal.GUEST)))
                .thenThrow(new BadCredentialsException("Internal authentication detail"));

        mockMvc.perform(post("/api/v1/auth/guest/login")
                .contentType(MediaType.APPLICATION_JSON).content(LOGIN_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.statusCode").value(401))
                .andExpect(jsonPath("$.message").value("Email hoặc mật khẩu không đúng"));
    }

    @Test
    void login_missingFields_returns400BeforeService() throws Exception {
        mockMvc.perform(post("/api/v1/auth/guest/login")
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.statusCode").value(400));
        verifyNoInteractions(authService);
    }

    @Test
    void me_withoutToken_returns401BeforeController() throws Exception {
        mockMvc.perform(get("/api/v1/auth/guest/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andExpect(jsonPath("$.statusCode").value(401));
        verifyNoInteractions(authService);
    }

    @Test
    void me_withGuestToken_returnsCurrentUser() throws Exception {
        when(jwtDecoder.decode("valid-token")).thenReturn(jwt("valid-token", "GUEST"));
        when(authService.getMeForPortal(EMAIL, vn.staynest.feature.auth.AuthPortal.GUEST)).thenReturn(user());

        mockMvc.perform(get("/api/v1/auth/guest/me")
                .header(HttpHeaders.AUTHORIZATION, "Bearer valid-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value(EMAIL));
        verify(authService).getMeForPortal(EMAIL, vn.staynest.feature.auth.AuthPortal.GUEST);
    }

    @Test
    void me_withInvalidToken_returns401() throws Exception {
        when(jwtDecoder.decode("invalid-token")).thenThrow(new BadJwtException("Invalid token"));

        mockMvc.perform(get("/api/v1/auth/guest/me")
                .header(HttpHeaders.AUTHORIZATION, "Bearer invalid-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.statusCode").value(401));
        verifyNoInteractions(authService);
    }

    @Test
    void me_withUnsupportedRole_returns403() throws Exception {
        when(jwtDecoder.decode("unknown-role-token"))
                .thenReturn(jwt("unknown-role-token", "UNKNOWN"));

        mockMvc.perform(get("/api/v1/auth/guest/me")
                .header(HttpHeaders.AUTHORIZATION, "Bearer unknown-role-token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.statusCode").value(403));
        verifyNoInteractions(authService);
    }

    @Test
    void unknownAuthRoute_isNotPublic() throws Exception {
        mockMvc.perform(get("/api/v1/auth/not-public"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.statusCode").value(401));
    }

    @Test
    void trustedCorsPreflight_doesNotRequireJwt() throws Exception {
        mockMvc.perform(options("/api/v1/auth/guest/me")
                .header(HttpHeaders.ORIGIN, "http://localhost:3000")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN,
                        "http://localhost:3000"));
        verifyNoInteractions(authService);
    }

    @Test
    void refresh_invalidToken_returns401Json() throws Exception {
        when(authService.refreshForPortal(any(HttpServletRequest.class),
                any(HttpServletResponse.class), eq(vn.staynest.feature.auth.AuthPortal.GUEST)))
                .thenThrow(new InvalidRefreshTokenException(
                        "Refresh token đã bị thu hồi"));

        mockMvc.perform(post("/api/v1/auth/guest/refresh").header("Origin","http://localhost:3001")
                .cookie(new Cookie("guest_refresh_token", "old-refresh-cookie")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.statusCode").value(401))
                .andExpect(jsonPath("$.message")
                        .value("Refresh token đã bị thu hồi"))
                .andExpect(jsonPath("$.data").isEmpty());

        verify(authService).refreshForPortal(any(HttpServletRequest.class),
                any(HttpServletResponse.class), eq(vn.staynest.feature.auth.AuthPortal.GUEST));
    }

    @Test
    void refresh_success_returns200AndSafeResponse() throws Exception {
        when(authService.refreshForPortal(any(HttpServletRequest.class),
                any(HttpServletResponse.class), eq(vn.staynest.feature.auth.AuthPortal.GUEST)))
                .thenReturn(new LoginResponse("refreshed-access-token", 900L, user()));

        mockMvc.perform(post("/api/v1/auth/guest/refresh").header("Origin","http://localhost:3001")
                .cookie(new Cookie("guest_refresh_token", "old-refresh-cookie")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statusCode").value(200))
                .andExpect(jsonPath("$.data.accessToken")
                        .value("refreshed-access-token"))
                .andExpect(jsonPath("$.data.expiresIn").value(900))
                .andExpect(jsonPath("$.data.user.email").value(EMAIL))
                .andExpect(jsonPath("$.data.refreshToken").doesNotExist());

        verify(authService).refreshForPortal(any(HttpServletRequest.class),
                any(HttpServletResponse.class), eq(vn.staynest.feature.auth.AuthPortal.GUEST));
    }
}
