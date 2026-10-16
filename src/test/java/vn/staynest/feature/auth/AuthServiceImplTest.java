package vn.staynest.feature.auth;

import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import org.mockito.ArgumentCaptor;
import vn.staynest.exception.InvalidRefreshTokenException;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import vn.staynest.feature.auth.dto.LoginRequest;
import vn.staynest.feature.user.User;
import vn.staynest.feature.user.UserRepository;
import vn.staynest.security.JwtConfig;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import jakarta.servlet.http.Cookie;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

        @Mock
        UserRepository userRepository;
        @Mock
        RefreshTokenRepository refreshTokenRepository;
        @Mock
        PasswordEncoder passwordEncoder;
        @Mock
        AuthenticationManager authenticationManager;
        @Mock
        JwtConfig jwtConfig;

        private AuthServiceImpl service;
        private NimbusJwtDecoder decoder;

        @BeforeEach
        void setUp() {
                // ① Khóa chỉ dùng cho test, không phải secret của ứng dụng.
                var key = new SecretKeySpec(
                                "staynest-unit-test-key-at-least-32-bytes"
                                                .getBytes(StandardCharsets.UTF_8),
                                "HmacSHA256");

                // ② Dùng encoder/decoder thật để kiểm tra chữ ký HS256.
                var encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));

                decoder = NimbusJwtDecoder.withSecretKey(key)
                                .macAlgorithm(MacAlgorithm.HS256)
                                .build();

                service = new AuthServiceImpl(
                                userRepository,
                                refreshTokenRepository,
                                passwordEncoder,
                                authenticationManager,
                                encoder,
                                jwtConfig);
        }

        @Test
        void login_validCredentials_returnsUserAndValidJwt() throws Exception {
                var user = new User();
                user.setId(1L);
                user.setFullName("Test User");
                user.setEmail("test@example.com");
                user.setRole(User.UserRole.GUEST);

                when(userRepository.findByEmail(user.getEmail()))
                                .thenReturn(Optional.of(user));

                when(jwtConfig.getAccessTokenExpiration())
                                .thenReturn(900_000L);
                when(jwtConfig.getRefreshTokenExpiration())
                                .thenReturn(259_200_000L);

                var response = new MockHttpServletResponse();
                var beforeIssue = LocalDateTime.now();

                var result = service.login(
                                new LoginRequest(user.getEmail(), "password123"),
                                response);
                var afterIssue = LocalDateTime.now();

                // ③ Decode thật: sai chữ ký hoặc thuật toán sẽ làm test lỗi.
                var jwt = decoder.decode(result.accessToken());

                assertEquals(user.getEmail(), jwt.getSubject());
                assertEquals("GUEST", jwt.getClaimAsString("role"));
                assertEquals(
                                900L,
                                Duration.between(
                                                jwt.getIssuedAt(), jwt.getExpiresAt()).toSeconds());

                assertEquals(900L, result.expiresIn());
                assertEquals(user.getId(), result.user().id());
                assertEquals(user.getEmail(), result.user().email());

                // ④ Refresh token vẫn được cấp qua cookie.
                var cookie = response.getCookie("refresh_token");
                assertNotNull(cookie);
                assertTrue(cookie.isHttpOnly());

                verify(authenticationManager).authenticate(
                                any(UsernamePasswordAuthenticationToken.class));
                var captor = ArgumentCaptor.forClass(RefreshToken.class);
                verify(refreshTokenRepository).save(captor.capture());
                var savedToken = captor.getValue();
                assertEquals(user.getId(), savedToken.getUserId());
                assertFalse(savedToken.getRevoked());
                assertRefreshTokenPolicy(cookie, savedToken, beforeIssue, afterIssue);
        }

        @Test
        void login_invalidCredentials_doesNotCreateRefreshToken() {
                doThrow(new BadCredentialsException("Invalid credentials"))
                                .when(authenticationManager)
                                .authenticate(any(UsernamePasswordAuthenticationToken.class));

                var response = new MockHttpServletResponse();

                assertThrows(
                                BadCredentialsException.class,
                                () -> service.login(
                                                new LoginRequest("test@example.com", "wrong-password"),
                                                response));

                // ⑤ Xác thực thất bại thì không được tiếp tục cấp token.
                verifyNoInteractions(userRepository, refreshTokenRepository);
                assertNull(response.getCookie("refresh_token"));
        }

        // Token mẫu và SHA-256 tương ứng, chỉ dùng cho test.
        private static final String LOGOUT_RAW_TOKEN = "refresh-token-for-logout-test";

        private static final String LOGOUT_TOKEN_HASH = "67f87987695023da7e1fe3865a9d2c8de1a3f7527c0f6490023ddfd9ebc6721c";

        // Tạo request giả có cookie giống request từ client.
        private MockHttpServletRequest requestWithRefreshCookie() {
                var request = new MockHttpServletRequest();

                request.setCookies(
                                new Cookie("refresh_token", LOGOUT_RAW_TOKEN));

                return request;
        }

        // Kiểm tra response có yêu cầu client xóa đúng cookie.
        private void assertRefreshCookieCleared(
                        MockHttpServletResponse response) {

                var cookie = response.getCookie("refresh_token");

                assertNotNull(cookie);
                assertEquals("", cookie.getValue());
                assertEquals(0, cookie.getMaxAge());
                assertEquals("/api/v1/auth", cookie.getPath());
                assertTrue(cookie.isHttpOnly());
        }

        @Test
        void logout_validCookie_revokesStoredTokenAndClearsCookie() {
                // GIVEN: DB giả có token chưa bị thu hồi.
                var storedToken = new RefreshToken();
                storedToken.setTokenHash(LOGOUT_TOKEN_HASH);
                storedToken.setRevoked(false);

                when(refreshTokenRepository.findByTokenHash(LOGOUT_TOKEN_HASH))
                                .thenReturn(Optional.of(storedToken));

                var response = new MockHttpServletResponse();

                // WHEN: client gửi cookie chứa token gốc để logout.
                service.logout(requestWithRefreshCookie(), response);

                // THEN: service tìm bằng hash, thu hồi và lưu token.
                verify(refreshTokenRepository)
                                .findByTokenHash(LOGOUT_TOKEN_HASH);

                assertTrue(storedToken.getRevoked());

                verify(refreshTokenRepository).save(storedToken);

                assertRefreshCookieCleared(response);

                verifyNoInteractions(userRepository, authenticationManager);
        }

        @Test
        void logout_withoutCookie_onlyClearsCookie() {
                var request = new MockHttpServletRequest();
                var response = new MockHttpServletResponse();

                service.logout(request, response);

                verifyNoInteractions(refreshTokenRepository);
                assertRefreshCookieCleared(response);
        }

        @Test
        void logout_unknownCookie_clearsCookieWithoutSaving() {
                // DB giả không có bản ghi tương ứng.
                when(refreshTokenRepository.findByTokenHash(LOGOUT_TOKEN_HASH))
                                .thenReturn(Optional.empty());

                var response = new MockHttpServletResponse();

                service.logout(requestWithRefreshCookie(), response);

                verify(refreshTokenRepository)
                                .findByTokenHash(LOGOUT_TOKEN_HASH);

                verify(refreshTokenRepository, never())
                                .save(any(RefreshToken.class));

                assertRefreshCookieCleared(response);
        }

        @Test
        void logout_twice_keepsTokenRevokedAndClearsBothResponses() {
                var storedToken = new RefreshToken();
                storedToken.setTokenHash(LOGOUT_TOKEN_HASH);
                storedToken.setRevoked(false);

                when(refreshTokenRepository.findByTokenHash(LOGOUT_TOKEN_HASH))
                                .thenReturn(Optional.of(storedToken));

                var firstResponse = new MockHttpServletResponse();
                var secondResponse = new MockHttpServletResponse();

                service.logout(requestWithRefreshCookie(), firstResponse);
                service.logout(requestWithRefreshCookie(), secondResponse);

                assertTrue(storedToken.getRevoked());

                assertRefreshCookieCleared(firstResponse);
                assertRefreshCookieCleared(secondResponse);
        }

    private static final String REFRESH_RAW_TOKEN = "refresh-token-for-refresh-test";
    private static final String REFRESH_TOKEN_HASH =
            "6303b2999c3a4e3a6eef7ccdf22a29834af0e6147683040329c646f57c317546";

    private MockHttpServletRequest refreshRequest(String rawToken) {
        var request = new MockHttpServletRequest();
        request.setCookies(new Cookie("refresh_token", rawToken));
        return request;
    }

    private RefreshToken validStoredRefreshToken() {
        var token = new RefreshToken();
        token.setUserId(1L);
        token.setTokenHash(REFRESH_TOKEN_HASH);
        token.setRevoked(false);
        token.setExpiresAt(LocalDateTime.now().plusDays(1));
        return token;
    }

    private void assertRefreshRejected(
            MockHttpServletRequest request, String expectedMessage) {
        var response = new MockHttpServletResponse();

        var ex = assertThrows(InvalidRefreshTokenException.class,
                () -> service.refresh(request, response));

        assertEquals(expectedMessage, ex.getMessage());
        assertNull(response.getCookie("refresh_token"));
    }

    @Test
    void refresh_withoutCookie_rejectsBeforeRepository() {
        assertRefreshRejected(new MockHttpServletRequest(),
                "Không tìm thấy refresh token");

        verifyNoInteractions(refreshTokenRepository, userRepository);
    }

    @Test
    void refresh_emptyCookie_rejectsBeforeRepository() {
        assertRefreshRejected(refreshRequest(""),
                "Không tìm thấy refresh token");

        verifyNoInteractions(refreshTokenRepository, userRepository);
    }

    @Test
    void refresh_unknownCookie_rejectsWithoutIssuingToken() {
        when(refreshTokenRepository.findByTokenHash(REFRESH_TOKEN_HASH))
                .thenReturn(Optional.empty());

        assertRefreshRejected(refreshRequest(REFRESH_RAW_TOKEN),
                "Refresh token không hợp lệ");

        verify(refreshTokenRepository).findByTokenHash(REFRESH_TOKEN_HASH);
        verify(refreshTokenRepository, never()).save(any(RefreshToken.class));
        verifyNoInteractions(userRepository);
    }

    @Test
    void refresh_revokedToken_rejectsWithoutIssuingToken() {
        var token = validStoredRefreshToken();
        token.setRevoked(true);
        when(refreshTokenRepository.findByTokenHash(REFRESH_TOKEN_HASH))
                .thenReturn(Optional.of(token));

        assertRefreshRejected(refreshRequest(REFRESH_RAW_TOKEN),
                "Refresh token đã bị thu hồi");
    }

    @Test
    void refresh_expiredToken_rejectsWithoutIssuingToken() {
        var token = validStoredRefreshToken();
        token.setExpiresAt(LocalDateTime.now().minusMinutes(1));
        when(refreshTokenRepository.findByTokenHash(REFRESH_TOKEN_HASH))
                .thenReturn(Optional.of(token));

        assertRefreshRejected(refreshRequest(REFRESH_RAW_TOKEN),
                "Refresh token đã hết hạn");

        verify(refreshTokenRepository, never()).save(any(RefreshToken.class));
        verifyNoInteractions(userRepository);
    }

    @Test
    void refresh_missingUser_rejectsWithoutIssuingToken() {
        var token = validStoredRefreshToken();
        when(refreshTokenRepository.findByTokenHash(REFRESH_TOKEN_HASH))
                .thenReturn(Optional.of(token));
        when(userRepository.findById(1L)).thenReturn(Optional.empty());

        assertRefreshRejected(refreshRequest(REFRESH_RAW_TOKEN),
                "Phiên đăng nhập không còn hợp lệ");
    }

    @Test
    void refresh_validToken_rotatesAndRejectsSequentialReplay() throws Exception {
        var oldToken = validStoredRefreshToken();
        var user = new User();
        user.setId(1L);
        user.setEmail("test@example.com");
        user.setFullName("Test User");
        user.setRole(User.UserRole.GUEST);

        when(refreshTokenRepository.findByTokenHash(REFRESH_TOKEN_HASH))
                .thenReturn(Optional.of(oldToken));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(jwtConfig.getAccessTokenExpiration()).thenReturn(900_000L);
        when(jwtConfig.getRefreshTokenExpiration()).thenReturn(259_200_000L);

        var response = new MockHttpServletResponse();
        var beforeIssue = LocalDateTime.now();
        var result = service.refresh(refreshRequest(REFRESH_RAW_TOKEN), response);
        var afterIssue = LocalDateTime.now();

        // JWT decoder thật đã được khởi tạo trong setUp() hiện có.
        var jwt = decoder.decode(result.accessToken());
        assertEquals(user.getEmail(), jwt.getSubject());
        assertEquals("GUEST", jwt.getClaimAsString("role"));
        assertEquals(900L, result.expiresIn());
        assertEquals(user.getId(), result.user().id());
        assertEquals(900L, Duration.between(
                jwt.getIssuedAt(), jwt.getExpiresAt()).toSeconds());

        var cookie = response.getCookie("refresh_token");
        assertNotNull(cookie);
        assertNotEquals(REFRESH_RAW_TOKEN, cookie.getValue());
        assertFalse(cookie.getValue().isBlank());
        assertTrue(cookie.isHttpOnly());
        assertEquals("/api/v1/auth", cookie.getPath());
        assertTrue(oldToken.getRevoked());

        // Hai lần lưu: thu hồi token cũ và lưu token mới.
        var captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository, times(2)).save(captor.capture());
        var newToken = captor.getAllValues().stream()
                .filter(token -> token != oldToken)
                .findFirst().orElseThrow();

        assertEquals(user.getId(), newToken.getUserId());
        assertFalse(newToken.getRevoked());
        assertRefreshTokenPolicy(cookie, newToken, beforeIssue, afterIssue);

        // Dùng lại T1 sau khi refresh thành công phải bị từ chối.
        assertRefreshRejected(refreshRequest(REFRESH_RAW_TOKEN),
                "Refresh token đã bị thu hồi");
    }

    private void assertRefreshTokenPolicy(
            Cookie cookie, RefreshToken storedToken,
            LocalDateTime beforeIssue, LocalDateTime afterIssue) throws Exception {
        assertNotNull(cookie);
        assertTrue(cookie.isHttpOnly());
        assertEquals("/api/v1/auth", cookie.getPath());
        assertEquals(259_200, cookie.getMaxAge());
        assertEquals(32, Base64.getUrlDecoder().decode(cookie.getValue()).length);

        String expectedHash = HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(
                        cookie.getValue().getBytes(StandardCharsets.UTF_8)));
        assertEquals(expectedHash, storedToken.getTokenHash());
        assertNotEquals(cookie.getValue(), storedToken.getTokenHash());

        // Thời điểm cấp nằm giữa hai mốc bao quanh lời gọi service.
        assertFalse(storedToken.getExpiresAt().isBefore(beforeIssue.plusDays(3)));
        assertFalse(storedToken.getExpiresAt().isAfter(afterIssue.plusDays(3)));
    }
}
