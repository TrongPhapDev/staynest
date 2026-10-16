// AuthServiceImpl.java
package vn.staynest.feature.auth;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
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
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;

@Service
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;

    private final AuthenticationManager authenticationManager;

    private final JwtEncoder jwtEncoder;
    private final JwtConfig jwtConfig;
    private final SecureRandom secureRandom = new SecureRandom();

    public AuthServiceImpl(UserRepository userRepository, RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder, AuthenticationManager authenticationManager, JwtEncoder jwtEncoder,
            JwtConfig jwtConfig) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtEncoder = jwtEncoder;
        this.jwtConfig = jwtConfig;
    }

    // register

    @Override
    @Transactional // nếu save() lỗi -> rollback, không để data nửa vời
    public RegisterResponse register(RegisterRequest request) {
        if (userRepository.existsByEmail(request.email()))
            // Check trước khi tạo — throw exception có nghĩa thay vì lỗi SQL unique
            // constraint
            throw new DuplicateResourceException("Email đã được sử dụng: " + request.email());

        var user = new User();
        user.setEmail(request.email());
        user.setFullName(request.fullName());
        user.setPasswordHash(passwordEncoder.encode(request.password())); // hash trước khi lưu

        user.setRole(User.UserRole.GUEST); // register luôn tạo guest - client không được chọn role

        return RegisterResponse.fromEntity(userRepository.save(user));
    }

    // login
    @Override
    @Transactional
    public LoginResponse login(LoginRequest request, HttpServletResponse response) {
        // Spring security verify email + password - nếu sai -> badcredentialException
        // -> 401
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.email(), request.password()));

        var user = userRepository.findByEmail(request.email())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        String accessToken = generateAccessToken(user);
        String refreshTokenValue = generateRefreshToken(user);
        // lưu hash vào DB trả plain về client
        setRefreshTokenCookie(response, refreshTokenValue);
        // Httponly cookie cho browser spa

        return buildLoginResponse(user, accessToken);
    }

    // refresh
    @Override
    @Transactional
    public LoginResponse refresh(HttpServletRequest request, HttpServletResponse response) {
        String refreshTokenValue = extractRefreshTokenFromCookie(request);
        if (refreshTokenValue == null || refreshTokenValue.isBlank()) {
            throw new InvalidRefreshTokenException("Không tìm thấy refresh token");
        }

        var storedToken = refreshTokenRepository.findByTokenHash(sha256(refreshTokenValue))
                .orElseThrow(() -> new InvalidRefreshTokenException("Refresh token không hợp lệ"));

        if (storedToken.getRevoked()) {
            throw new InvalidRefreshTokenException("Refresh token đã bị thu hồi");
        }

        // phải nằm trong tương lai bằng hiện tại cũng hết hạn
        if (!storedToken.getExpiresAt().isAfter(LocalDateTime.now())) {
            throw new InvalidRefreshTokenException("Refresh token đã hết hạn");
        }

        var user = userRepository.findById(storedToken.getUserId())
                .orElseThrow(() -> new InvalidRefreshTokenException("Phiên đăng nhập không còn hợp lệ"));

        storedToken.setRevoked(true);
        refreshTokenRepository.save(storedToken);

        String newAccessToken = generateAccessToken(user);
        String newRefreshToken = generateRefreshToken(user);

        setRefreshTokenCookie(response, newRefreshToken);

        return buildLoginResponse(user, newAccessToken);
    }

    // logout
    @Override
    @Transactional
    public void logout(HttpServletRequest request, HttpServletResponse response) {
        String refreshToKenValue = extractRefreshTokenFromCookie(request);
        if (refreshToKenValue != null) {
            String tokenHash = sha256(refreshToKenValue);

            refreshTokenRepository.findByTokenHash(tokenHash)
                    .ifPresent(token -> {
                        token.setRevoked(true);
                        refreshTokenRepository.save(token);
                    });
        }
        clearRefreshTokenCookie(response); // clear cookie dù có token hay không
    }

    // get me
    @Override
    @Transactional(readOnly = true) // readOnly=true -> Hibernate không track changes -> nhanh hơn
    public AuthUserResponse getMe(String email) {
        return userRepository.findByEmail(email)
                .map(AuthUserResponse::fromEntity)
                .orElseThrow(() -> new ResourceNotFoundException("User not found:" + email));
    }

    private String generateAccessToken(User user) {
        Instant now = Instant.now(); // ① Dùng chung một mốc thời gian.

        var claims = JwtClaimsSet.builder()
                .subject(user.getEmail()) // ② /auth/me đang dùng subject là email.
                .claim("userId", user.getId())
                .claim("role", user.getRole().name()) // ③ SecurityConfig đọc claim role.
                .issuedAt(now)
                .expiresAt(
                        now.plusMillis(jwtConfig.getAccessTokenExpiration()))
                .build();

        var header = JwsHeader
                .with(MacAlgorithm.HS256) // ④ Khớp JwtDecoder hiện tại.
                .type("JWT")
                .build();

        return jwtEncoder
                .encode(JwtEncoderParameters.from(header, claims)) // ⑤ Ký token.
                .getTokenValue();
    }

    private LoginResponse buildLoginResponse(User user, String accessToken) {
        long expiresIn = Duration
                .ofMillis(jwtConfig.getAccessTokenExpiration()) // config dang la ms
                .toSeconds();

        return new LoginResponse(
                accessToken,
                expiresIn,
                AuthUserResponse.fromEntity(user));
    }

    private String generateRefreshToken(User user) {
        // 32 byte ngau nhien = 256 bit
        byte[] randomBytes = new byte[32];
        secureRandom.nextBytes(randomBytes);

        // chuyen byte thanh cuoi phu hop cho cookie/url
        String tokenValue = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(randomBytes);

        Duration refreshTtl = Duration.ofMillis(
                jwtConfig.getRefreshTokenExpiration());

        var refreshToken = new RefreshToken();
        refreshToken.setUserId(user.getId());
        refreshToken.setTokenHash(sha256(tokenValue)); // DB van chi luu hash
        refreshToken.setExpiresAt(LocalDateTime.now().plus(refreshTtl));
        refreshToken.setRevoked(false);
        refreshTokenRepository.save(refreshToken);

        return tokenValue; // raw token duoc helper cookie gui cho client
    }

    private String sha256(String input) {
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(input.getBytes()));
        } catch (Exception e) {
            throw new RuntimeException("SHA-256 error", e);
        }
    }

    private void setRefreshTokenCookie(HttpServletResponse response, String tokenValue) {
        Duration refreshTtl = Duration.ofMillis(
                jwtConfig.getRefreshTokenExpiration());
        var cookie = new Cookie("refresh_token", tokenValue);
        cookie.setHttpOnly(true);
        cookie.setPath("/api/v1/auth");
        cookie.setMaxAge(Math.toIntExact(refreshTtl.toSeconds()));
        response.addCookie(cookie);
    }

    private void clearRefreshTokenCookie(HttpServletResponse response) {
        var cookie = new Cookie("refresh_token", "");
        cookie.setHttpOnly(true);
        cookie.setPath("/api/v1/auth");
        cookie.setMaxAge(0); // maxAge=0 -> browser xoa cookie ngay
        response.addCookie(cookie);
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
