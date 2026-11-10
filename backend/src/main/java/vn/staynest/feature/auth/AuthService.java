package vn.staynest.feature.auth;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.persistence.EntityManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.staynest.exception.DuplicateResourceException;
import vn.staynest.exception.InvalidRefreshTokenException;
import vn.staynest.exception.ResourceNotFoundException;
import vn.staynest.feature.auth.dto.*;
import vn.staynest.feature.user.User;
import vn.staynest.feature.user.UserRepository;
import vn.staynest.security.JwtConfig;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtEncoder jwtEncoder;
    private final JwtConfig jwtConfig;
    private final EntityManager em;
    private final jakarta.validation.Validator validator;
    private final boolean refreshCookieSecure;
    private final TransactionTemplate sessions;
    private final java.time.Clock clock;
    private final java.time.ZoneId legacyZone;
    private final SecureRandom secureRandom = new SecureRandom();

    public AuthService(UserRepository userRepository, RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder, AuthenticationManager authenticationManager, JwtEncoder jwtEncoder,
            JwtConfig jwtConfig, EntityManager em, jakarta.validation.Validator validator,
            @org.springframework.beans.factory.annotation.Value("${app.auth.cookie.secure:false}") boolean refreshCookieSecure,
            PlatformTransactionManager transactionManager, java.time.Clock clock,
            @org.springframework.beans.factory.annotation.Value("${app.auth.legacy-zone:}") String legacyZone) {
        this.legacyZone = legacyZone.isBlank() ? java.time.ZoneId.systemDefault() : java.time.ZoneId.of(legacyZone);
        this.clock = clock;
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtEncoder = jwtEncoder;
        this.jwtConfig = jwtConfig;
        this.em = em;
        this.validator = validator;
        this.refreshCookieSecure = refreshCookieSecure;
        this.sessions = new TransactionTemplate(transactionManager);
        this.sessions.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.sessions.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        this.sessions.setTimeout(15);
    }

    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW,
            isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED, timeout = 15)
    public RegisterResponse register(RegisterRequest request) {
        if (request == null || !validator.validate(request).isEmpty()
                || request.fullName().codePoints().anyMatch(Character::isISOControl)) {
            throw new vn.staynest.exception.InvalidRequestException("Thông tin đăng ký không hợp lệ");
        }
        if (userRepository.existsByEmail(request.email())) {
            throw new DuplicateResourceException("Email đã được sử dụng");
        }
        var user = new User();
        user.setEmail(request.email());
        user.setFullName(request.fullName());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(User.UserRole.GUEST);
        user.setStatus(User.UserStatus.ACTIVE);
        try {
            return RegisterResponse.fromEntity(userRepository.saveAndFlush(user));
        } catch (org.springframework.dao.DataIntegrityViolationException ex) {
            for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
                if (cause instanceof java.sql.SQLException sql && sql.getErrorCode() == 1062) {
                    throw new DuplicateResourceException("Email đã được sử dụng");
                }
            }
            throw ex;
        }
    }

    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW,
            isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED, timeout = 15)
    public LoginResponse login(LoginRequest request, HttpServletResponse response) {
        return loginInternal(request, response, null);
    }

    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW,
            isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED, timeout = 15)
    public LoginResponse loginForPortal(LoginRequest request, HttpServletResponse response, AuthPortal portal) {
        return loginInternal(request, response, java.util.Objects.requireNonNull(portal));
    }

    private LoginResponse loginInternal(LoginRequest request, HttpServletResponse response, AuthPortal portal) {
        if (request == null || !validator.validate(request).isEmpty()) {
            throw new vn.staynest.exception.InvalidRequestException("Thông tin đăng nhập không hợp lệ");
        }

        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.email(), request.password()));

        var user = userRepository.findAuthLockedByEmail(request.email())
                .orElseThrow(() -> new org.springframework.security.authentication.BadCredentialsException(
                        "Thông tin đăng nhập không hợp lệ"));
        em.refresh(user, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
        if (user.getStatus() != User.UserStatus.ACTIVE) {
            throw new org.springframework.security.authentication.LockedException("Tài khoản không hợp lệ");
        }

        if (portal != null && user.getRole() != portal.role()) {
            throw new org.springframework.security.authentication.BadCredentialsException("Thông tin đăng nhập không hợp lệ cho khu vực này");
        }
        String accessToken = generateAccessToken(user);
        String refreshTokenValue = portal == null ? generateRefreshToken(user)
                : generateRefreshToken(user, portal.familyPrefix() + java.util.UUID.randomUUID());

        if (portal == null) setRefreshTokenCookie(response, refreshTokenValue);
        else setPortalCookies(response, portal, accessToken, refreshTokenValue);

        return buildLoginResponse(user, accessToken);
    }

    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    public LoginResponse refresh(HttpServletRequest request, HttpServletResponse response) {
        String raw = extractRefreshTokenFromCookie(request);
        if (raw == null || raw.isBlank()) throw new InvalidRefreshTokenException("Không tìm thấy refresh token");
        RefreshOutcome result = sessions.execute(status -> rotate(sha256(raw)));
        if (result == null) throw new IllegalStateException("Missing refresh transaction result");
        if (result.error() != null) throw new InvalidRefreshTokenException(result.error());
        setRefreshTokenCookie(response, result.raw());
        return result.login();
    }

    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    public LoginResponse refreshForPortal(HttpServletRequest request, HttpServletResponse response, AuthPortal portal) {
        java.util.Objects.requireNonNull(portal);
        String raw = portalCookie(request, portal.refreshCookie());
        if (raw == null || raw.isBlank()) throw new InvalidRefreshTokenException("Không tìm thấy phiên đăng nhập");
        RefreshOutcome result = sessions.execute(status -> rotate(sha256(raw), portal));
        if (result == null || result.error() != null) throw new InvalidRefreshTokenException("Phiên đăng nhập không còn hợp lệ cho khu vực này");
        setPortalCookies(response, portal, result.login().accessToken(), result.raw());
        return result.login();
    }

    private RefreshOutcome rotate(String hash) { return rotate(hash, null); }

    private RefreshOutcome rotate(String hash, AuthPortal portal) {
        LockedSession session = lockSession(hash);
        if (session == null) return RefreshOutcome.failed("Phiên đăng nhập không còn hợp lệ");
        User user = session.user();
        RefreshToken token = session.token();
        if (portal != null && !portalSessionMatches(portal, user, token)) {
            return RefreshOutcome.failed("Phiên đăng nhập không đúng khu vực");
        }
        if (token.getFamilyId() == null) {
            revokeFamily(user.getId(), null);
            return RefreshOutcome.failed("Phiên đăng nhập cũ cần đăng nhập lại");
        }
        if (Boolean.TRUE.equals(token.getRevoked())) {
            revokeFamily(user.getId(), token.getFamilyId());
            return RefreshOutcome.failed("Refresh token đã bị thu hồi");
        }
        if (token.getExpiresAt() == null || !token.expiresAtInstant(legacyZone).isAfter(clock.instant())) {
            return RefreshOutcome.failed("Refresh token đã hết hạn");
        }
        if (user.getStatus() != User.UserStatus.ACTIVE) {
            return RefreshOutcome.failed("Phiên đăng nhập không còn hợp lệ");
        }
        token.setRevoked(true);
        refreshTokenRepository.save(token);
        String access = generateAccessToken(user);
        String raw = generateRefreshToken(user, token.getFamilyId());
        return new RefreshOutcome(buildLoginResponse(user, access), raw, null);
    }

    private LockedSession lockSession(String hash) {
        var probe = refreshTokenRepository.findByTokenHash(hash).orElse(null);
        if (probe == null || probe.getUserId() == null) return null;
        var user = userRepository.findById(probe.getUserId()).orElse(null);
        if (user == null) return null;
        em.refresh(user, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
        var token = refreshTokenRepository.findLockedByTokenHash(hash).orElse(null);
        if (token == null) return null;
        em.refresh(token, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
        return user.getId().equals(token.getUserId()) ? new LockedSession(user, token) : null;
    }

    private void revokeFamily(Long userId, String familyId) {
        var members = familyId == null
                ? refreshTokenRepository.findAllByUserIdAndFamilyIdIsNullAndRevokedFalseOrderByIdAsc(userId)
                : refreshTokenRepository.findAllByUserIdAndFamilyIdAndRevokedFalseOrderByIdAsc(userId, familyId);
        for (var token : members) {
            em.refresh(token, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
            token.setRevoked(true);
            refreshTokenRepository.save(token);
        }
    }

    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    public void logout(HttpServletRequest request, HttpServletResponse response) {
        String raw = extractRefreshTokenFromCookie(request);
        if (raw != null && !raw.isBlank()) {
            sessions.executeWithoutResult(status -> {
                LockedSession session = lockSession(sha256(raw));
                if (session != null) revokeFamily(session.user().getId(), session.token().getFamilyId());
            });
        }
        clearRefreshTokenCookie(response);
    }

    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    public void logoutForPortal(HttpServletRequest request, HttpServletResponse response, AuthPortal portal) {
        java.util.Objects.requireNonNull(portal);
        String raw = portalCookie(request, portal.refreshCookie());
        if (raw != null && !raw.isBlank()) sessions.executeWithoutResult(status -> {
            LockedSession session = lockSession(sha256(raw));
            if (session != null && session.token().getFamilyId() != null
                    && session.token().getFamilyId().startsWith(portal.familyPrefix())) {
                revokeFamily(session.user().getId(), session.token().getFamilyId());
            }
        });
        addPortalCookie(response, portal.accessCookie(), "", 0);
        addPortalCookie(response, portal.refreshCookie(), "", 0);
    }

    @Transactional(readOnly = true)
    public AuthUserResponse sessionForPortal(HttpServletRequest request, AuthPortal portal) {
        java.util.Objects.requireNonNull(portal);
        String raw = portalCookie(request, portal.refreshCookie());
        if (raw == null || raw.isBlank()) throw new InvalidRefreshTokenException("Không tìm thấy phiên đăng nhập");
        RefreshToken token = refreshTokenRepository.findByTokenHash(sha256(raw)).orElse(null);
        User user = token == null || token.getUserId() == null ? null
                : userRepository.findSnapshotById(token.getUserId()).orElse(null);
        if (user == null || !portalSessionMatches(portal, user, token) || Boolean.TRUE.equals(token.getRevoked())
                || token.getExpiresAt() == null || !token.expiresAtInstant(legacyZone).isAfter(clock.instant())) {
            throw new InvalidRefreshTokenException("Phiên đăng nhập không còn hợp lệ");
        }
        return AuthUserResponse.fromEntity(user);
    }

    @Transactional(readOnly = true)
    public AuthUserResponse getMeForPortal(String email, AuthPortal portal) {
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null || user.getStatus() != User.UserStatus.ACTIVE || user.getRole() != portal.role()) {
            throw new org.springframework.security.access.AccessDeniedException("Tài khoản không được truy cập khu vực này");
        }
        return AuthUserResponse.fromEntity(user);
    }

    private boolean portalSessionMatches(AuthPortal portal, User user, RefreshToken token) {
        return user.getStatus() == User.UserStatus.ACTIVE && user.getRole() == portal.role()
                && token.getFamilyId() != null && token.getFamilyId().startsWith(portal.familyPrefix());
    }

    private String portalCookie(HttpServletRequest request, String name) {
        if (request.getCookies() == null) return null;
        return Arrays.stream(request.getCookies()).filter(cookie -> name.equals(cookie.getName()))
                .map(Cookie::getValue).findFirst().orElse(null);
    }

    private void setPortalCookies(HttpServletResponse response, AuthPortal portal, String access, String refresh) {
        addPortalCookie(response, portal.accessCookie(), access,
                Math.toIntExact(Duration.ofMillis(jwtConfig.getAccessTokenExpiration()).toSeconds()));
        addPortalCookie(response, portal.refreshCookie(), refresh,
                Math.toIntExact(Duration.ofMillis(jwtConfig.getRefreshTokenExpiration()).toSeconds()));
    }

    private void addPortalCookie(HttpServletResponse response, String name, String value, int age) {
        var cookie = new Cookie(name, value);
        cookie.setHttpOnly(true);
        cookie.setSecure(refreshCookieSecure);
        cookie.setAttribute("SameSite", "Lax");
        cookie.setPath("/");
        cookie.setMaxAge(age);
        response.addCookie(cookie);
    }

    private record LockedSession(User user, RefreshToken token) { }

    private record RefreshOutcome(LoginResponse login, String raw, String error) {
        static RefreshOutcome failed(String error) { return new RefreshOutcome(null, null, error); }
        @Override public String toString() { return "RefreshOutcome[success=" + (error == null) + "]"; }
    }

    @Transactional(readOnly = true)
    public AuthUserResponse getMe(String email) {
        return userRepository.findByEmail(email)
                .map(AuthUserResponse::fromEntity)
                .orElseThrow(() -> new ResourceNotFoundException("User not found:" + email));
    }

    private String generateAccessToken(User user) {
        Instant now = clock.instant();

        var claims = JwtClaimsSet.builder()
                .subject(user.getEmail())
                .claim("userId", user.getId())
                .claim("role", user.getRole().name())
                .issuedAt(now)
                .expiresAt(
                        now.plusMillis(jwtConfig.getAccessTokenExpiration()))
                .build();

        var header = JwsHeader
                .with(MacAlgorithm.HS256)
                .type("JWT")
                .build();

        return jwtEncoder
                .encode(JwtEncoderParameters.from(header, claims))
                .getTokenValue();
    }

    private LoginResponse buildLoginResponse(User user, String accessToken) {
        long expiresIn = Duration
                .ofMillis(jwtConfig.getAccessTokenExpiration())
                .toSeconds();

        return new LoginResponse(
            accessToken,
            expiresIn,
            AuthUserResponse.fromEntity(user));
    }

    private String generateRefreshToken(User user) {
        return generateRefreshToken(user, java.util.UUID.randomUUID().toString());
    }

    private String generateRefreshToken(User user, String familyId) {
        byte[] randomBytes = new byte[32];
        secureRandom.nextBytes(randomBytes);

        String tokenValue = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(randomBytes);

        Duration refreshTtl = Duration.ofMillis(
                jwtConfig.getRefreshTokenExpiration());

        var refreshToken = new RefreshToken();
        refreshToken.setUserId(user.getId());
        refreshToken.setFamilyId(familyId);
        refreshToken.setTokenHash(sha256(tokenValue));
        var issued = clock.instant();
        refreshToken.stampUtc(issued, issued.plus(refreshTtl));
        refreshToken.setRevoked(false);
        refreshTokenRepository.save(refreshToken);

        return tokenValue;
    }

    private String sha256(String input) {
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(input.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new RuntimeException("SHA-256 error", e);
        }
    }

    private void setRefreshTokenCookie(HttpServletResponse response, String tokenValue) {
        Duration ttl = Duration.ofMillis(jwtConfig.getRefreshTokenExpiration());
        response.addCookie(refreshCookie(tokenValue, Math.toIntExact(ttl.toSeconds())));
    }

    private void clearRefreshTokenCookie(HttpServletResponse response) {
        response.addCookie(refreshCookie("", 0));
    }

    private Cookie refreshCookie(String value, int maxAge) {
        var cookie = new Cookie("refresh_token", value);
        cookie.setHttpOnly(true);
        cookie.setSecure(refreshCookieSecure);
        cookie.setAttribute("SameSite", "Lax");
        cookie.setPath("/api/v1/auth");
        cookie.setMaxAge(maxAge);
        return cookie;
    }

    private String extractRefreshTokenFromCookie(HttpServletRequest request) {
        if (request.getCookies() == null)
            return null;
        return Arrays.stream(request.getCookies())
                .filter(c -> "refresh_token".equals(c.getName()))
                .map(Cookie::getValue)
                .findFirst().orElse(null);
    }
}
