package vn.staynest.feature.auth;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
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
    void login_validCredentials_returnsUserAndValidJwt() {
        var user = new User();
        user.setId(1L);
        user.setFullName("Test User");
        user.setEmail("test@example.com");
        user.setRole(User.UserRole.GUEST);

        when(userRepository.findByEmail(user.getEmail()))
                .thenReturn(Optional.of(user));

        when(jwtConfig.getAccessTokenExpiration())
                .thenReturn(900_000L);

        var response = new MockHttpServletResponse();

        var result = service.login(
                new LoginRequest(user.getEmail(), "password123"),
                response);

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
        verify(refreshTokenRepository).save(any(RefreshToken.class));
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
}