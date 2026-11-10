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
        @Mock
        jakarta.persistence.EntityManager em;

        @Mock
        jakarta.validation.Validator validator;

        @Mock org.springframework.transaction.PlatformTransactionManager transactionManager;
        private AuthService service;
        private NimbusJwtDecoder decoder;

        @BeforeEach
        void setUp() {
                                                                            
                var key = new SecretKeySpec(
                                "staynest-unit-test-key-at-least-32-bytes"
                                                .getBytes(StandardCharsets.UTF_8),
                                "HmacSHA256");

                                                                        
                var encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));

                decoder = NimbusJwtDecoder.withSecretKey(key)
                                .macAlgorithm(MacAlgorithm.HS256)
                                .build();

                service = new AuthService(
                                userRepository,
                                refreshTokenRepository,
                                passwordEncoder,
                                authenticationManager,
                                encoder,
                                jwtConfig, em, validator, false, transactionManager, java.time.Clock.systemUTC(),"");
                lenient().when(transactionManager.getTransaction(any())).thenAnswer(c -> new org.springframework.transaction.support.SimpleTransactionStatus());
        }

        @Test
        void login_validCredentials_returnsUserAndValidJwt() throws Exception {
                var user = new User();
                user.setId(1L);
                user.setFullName("Test User");
                user.setEmail("test@example.com");
                user.setRole(User.UserRole.GUEST);

                when(userRepository.findAuthLockedByEmail(user.getEmail()))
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

                                                                         
                verifyNoInteractions(userRepository, refreshTokenRepository);
                assertNull(response.getCookie("refresh_token"));
        }

                                                             
        private static final String LOGOUT_RAW_TOKEN = "refresh-token-for-logout-test";

        private static final String LOGOUT_TOKEN_HASH = "67f87987695023da7e1fe3865a9d2c8de1a3f7527c0f6490023ddfd9ebc6721c";

                                                             
        private MockHttpServletRequest requestWithRefreshCookie() {
                var request = new MockHttpServletRequest();

                request.setCookies(
                                new Cookie("refresh_token", LOGOUT_RAW_TOKEN));

                return request;
        }

                                                               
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
                                                          
                var storedToken = new RefreshToken();
                storedToken.setTokenHash(LOGOUT_TOKEN_HASH);
                storedToken.setRevoked(false);
                stubSession(storedToken, LOGOUT_TOKEN_HASH);

                when(refreshTokenRepository.findByTokenHash(LOGOUT_TOKEN_HASH))
                                .thenReturn(Optional.of(storedToken));

                var response = new MockHttpServletResponse();

                                                                    
                service.logout(requestWithRefreshCookie(), response);

                                                                     
                verify(refreshTokenRepository)
                                .findByTokenHash(LOGOUT_TOKEN_HASH);

                assertTrue(storedToken.getRevoked());

                verify(refreshTokenRepository).save(storedToken);

                assertRefreshCookieCleared(response);

                verifyNoInteractions(authenticationManager);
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
                stubSession(storedToken, LOGOUT_TOKEN_HASH);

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
        private static final String REFRESH_TOKEN_HASH = "6303b2999c3a4e3a6eef7ccdf22a29834af0e6147683040329c646f57c317546";

        private MockHttpServletRequest refreshRequest(String rawToken) {
                var request = new MockHttpServletRequest();
                request.setCookies(new Cookie("refresh_token", rawToken));
                return request;
        }

        private RefreshToken validStoredRefreshToken() {
                var token = new RefreshToken();
                token.setUserId(1L);
                token.setFamilyId("family-test");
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
                                "Phiên đăng nhập không còn hợp lệ");

                verify(refreshTokenRepository).findByTokenHash(REFRESH_TOKEN_HASH);
                verify(refreshTokenRepository, never()).save(any(RefreshToken.class));
                verifyNoInteractions(userRepository);
        }

        @Test
        void refresh_revokedToken_rejectsWithoutIssuingToken() {
                var token = validStoredRefreshToken();
                token.setRevoked(true);
                stubSession(token, REFRESH_TOKEN_HASH);
                when(refreshTokenRepository.findByTokenHash(REFRESH_TOKEN_HASH))
                                .thenReturn(Optional.of(token));

                assertRefreshRejected(refreshRequest(REFRESH_RAW_TOKEN),
                                "Refresh token đã bị thu hồi");
        }

        @Test
        void refresh_expiredToken_rejectsWithoutIssuingToken() {
                var token = validStoredRefreshToken();
                token.setExpiresAt(LocalDateTime.now().minusMinutes(1));
                stubSession(token, REFRESH_TOKEN_HASH);
                when(refreshTokenRepository.findByTokenHash(REFRESH_TOKEN_HASH))
                                .thenReturn(Optional.of(token));

                assertRefreshRejected(refreshRequest(REFRESH_RAW_TOKEN),
                                "Refresh token đã hết hạn");

                verify(refreshTokenRepository, never()).save(any(RefreshToken.class));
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
                when(refreshTokenRepository.findLockedByTokenHash(REFRESH_TOKEN_HASH))
                                .thenReturn(Optional.of(oldToken));
                when(userRepository.findById(1L)).thenReturn(Optional.of(user));
                when(jwtConfig.getAccessTokenExpiration()).thenReturn(900_000L);
                when(jwtConfig.getRefreshTokenExpiration()).thenReturn(259_200_000L);

                var response = new MockHttpServletResponse();
                var beforeIssue = LocalDateTime.now();
                var result = service.refresh(refreshRequest(REFRESH_RAW_TOKEN), response);
                var afterIssue = LocalDateTime.now();

                                                                           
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

                                                                  
                var captor = ArgumentCaptor.forClass(RefreshToken.class);
                verify(refreshTokenRepository, times(2)).save(captor.capture());
                var newToken = captor.getAllValues().stream()
                                .filter(token -> token != oldToken)
                                .findFirst().orElseThrow();

                assertEquals(user.getId(), newToken.getUserId());
                assertEquals(oldToken.getFamilyId(), newToken.getFamilyId());
                assertFalse(newToken.getRevoked());
                assertRefreshTokenPolicy(cookie, newToken, beforeIssue, afterIssue);

                                                                          
                assertRefreshRejected(refreshRequest(REFRESH_RAW_TOKEN),
                                "Refresh token đã bị thu hồi");
        }

        @Test
        void loginLockedAfterAuthenticationDoesNotIssueCredentials() {
                var user = new User();
                user.setStatus(User.UserStatus.LOCKED);
                when(userRepository.findAuthLockedByEmail("locked@example.com")).thenReturn(Optional.of(user));
                var response = new MockHttpServletResponse();
                assertThrows(org.springframework.security.authentication.LockedException.class,
                                () -> service.login(new LoginRequest("locked@example.com", "password123"), response));
                verify(em).refresh(user, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
                verifyNoInteractions(refreshTokenRepository);
                assertNull(response.getCookie("refresh_token"));
        }

        @Test
        void refreshLockedUserDoesNotRevokeOrIssueToken() {
                var token = validStoredRefreshToken();
                var user = new User();
                user.setId(1L);
                user.setStatus(User.UserStatus.LOCKED);
                when(refreshTokenRepository.findByTokenHash(REFRESH_TOKEN_HASH)).thenReturn(Optional.of(token));
                when(userRepository.findById(1L)).thenReturn(Optional.of(user));
                when(refreshTokenRepository.findLockedByTokenHash(REFRESH_TOKEN_HASH)).thenReturn(Optional.of(token));
                assertRefreshRejected(refreshRequest(REFRESH_RAW_TOKEN), "Phiên đăng nhập không còn hợp lệ");
                verify(em).refresh(user, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
                verify(refreshTokenRepository).findLockedByTokenHash(any());
                verify(refreshTokenRepository, never()).save(any());
                assertFalse(token.getRevoked());
        }

        @Test
        void refreshRechecksRevocationAfterUserLockAndEntityRefresh() {
                var token = validStoredRefreshToken();
                var user = new User();
                user.setId(1L);
                when(refreshTokenRepository.findByTokenHash(REFRESH_TOKEN_HASH)).thenReturn(Optional.of(token));
                when(userRepository.findById(1L)).thenReturn(Optional.of(user));
                when(refreshTokenRepository.findLockedByTokenHash(REFRESH_TOKEN_HASH)).thenReturn(Optional.of(token));
                doAnswer(invocation -> {
                        if (invocation.getArgument(0) == token)
                                token.setRevoked(true);
                        return null;
                }).when(em).refresh(any(), eq(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE));
                assertRefreshRejected(refreshRequest(REFRESH_RAW_TOKEN), "Refresh token đã bị thu hồi");
                var order = inOrder(userRepository, refreshTokenRepository, em);
                order.verify(refreshTokenRepository).findByTokenHash(REFRESH_TOKEN_HASH);
                order.verify(userRepository).findById(1L);
                order.verify(em).refresh(user, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
                order.verify(refreshTokenRepository).findLockedByTokenHash(REFRESH_TOKEN_HASH);
                order.verify(em).refresh(token, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
                verify(refreshTokenRepository, never()).save(any());
        }

        @Test
        void refreshRechecksExpiryAfterWaitingForUserLock() {
                var token = validStoredRefreshToken();
                var user = new User();
                user.setId(1L);
                when(refreshTokenRepository.findByTokenHash(REFRESH_TOKEN_HASH)).thenReturn(Optional.of(token));
                when(userRepository.findById(1L)).thenReturn(Optional.of(user));
                when(refreshTokenRepository.findLockedByTokenHash(REFRESH_TOKEN_HASH)).thenReturn(Optional.of(token));
                doAnswer(invocation -> {
                        if (invocation.getArgument(0) == token)
                                token.setExpiresAt(LocalDateTime.now().minusSeconds(1));
                        return null;
                })
                                .when(em).refresh(any(), eq(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE));
                assertRefreshRejected(refreshRequest(REFRESH_RAW_TOKEN), "Refresh token đã hết hạn");
                verify(refreshTokenRepository, never()).save(any());
        }

        @Test
        void replayCommitsChildRevocationBeforeReturning401() {
                var parent = validStoredRefreshToken(); parent.setRevoked(true);
                stubSession(parent, REFRESH_TOKEN_HASH);
                when(refreshTokenRepository.findByTokenHash(REFRESH_TOKEN_HASH)).thenReturn(Optional.of(parent));
                var child = validStoredRefreshToken(); child.setTokenHash("child-hash");
                when(refreshTokenRepository.findAllByUserIdAndFamilyIdAndRevokedFalseOrderByIdAsc(1L,"family-test"))
                        .thenReturn(java.util.List.of(child));
                doAnswer(c -> { assertTrue(child.getRevoked()); return null; }).when(transactionManager).commit(any());
                assertRefreshRejected(refreshRequest(REFRESH_RAW_TOKEN), "Refresh token đã bị thu hồi");
                var order = inOrder(refreshTokenRepository, transactionManager);
                order.verify(refreshTokenRepository).save(child);
                order.verify(transactionManager).commit(any());
                verify(transactionManager, never()).rollback(any());
        }

        @Test
        void failedRotationCommitNeverEmitsCookie() {
                var token = validStoredRefreshToken(); stubSession(token, REFRESH_TOKEN_HASH);
                when(refreshTokenRepository.findByTokenHash(REFRESH_TOKEN_HASH)).thenReturn(Optional.of(token));
                var user = userRepository.findById(1L).orElseThrow();
                user.setEmail("test@example.com"); user.setRole(User.UserRole.GUEST);
                when(jwtConfig.getAccessTokenExpiration()).thenReturn(900000L);
                when(jwtConfig.getRefreshTokenExpiration()).thenReturn(259200000L);
                doThrow(new org.springframework.transaction.TransactionSystemException("commit failed"))
                        .when(transactionManager).commit(any());
                var response = new MockHttpServletResponse();
                assertThrows(org.springframework.transaction.TransactionSystemException.class,
                        () -> service.refresh(refreshRequest(REFRESH_RAW_TOKEN), response));
                assertNull(response.getCookie("refresh_token"));
        }

        private void stubSession(RefreshToken token, String hash) {
                token.setUserId(1L);
                token.setFamilyId("family-test");
                var user = new User(); user.setId(1L);
                when(userRepository.findById(1L)).thenReturn(Optional.of(user));
                when(refreshTokenRepository.findLockedByTokenHash(hash)).thenReturn(Optional.of(token));
                lenient().when(refreshTokenRepository.findAllByUserIdAndFamilyIdAndRevokedFalseOrderByIdAsc(1L,"family-test"))
                        .thenAnswer(c -> token.getRevoked() ? java.util.List.of() : java.util.List.of(token));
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

                                                                            
                assertTrue(storedToken.isTimestampsUtc());
                assertFalse(storedToken.expiresAtInstant(java.time.ZoneId.systemDefault()).isBefore(beforeIssue.atZone(java.time.ZoneId.systemDefault()).toInstant().plus(java.time.Duration.ofDays(3))));
                assertFalse(storedToken.expiresAtInstant(java.time.ZoneId.systemDefault()).isAfter(afterIssue.atZone(java.time.ZoneId.systemDefault()).toInstant().plus(java.time.Duration.ofDays(3))));
        }
}
