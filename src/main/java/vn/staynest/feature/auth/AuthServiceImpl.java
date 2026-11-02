                       
package vn.staynest.feature.auth;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.persistence.EntityManager;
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
    private final EntityManager em;
    private final SecureRandom secureRandom = new SecureRandom();

    public AuthServiceImpl(UserRepository userRepository, RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder, AuthenticationManager authenticationManager, JwtEncoder jwtEncoder,
            JwtConfig jwtConfig, EntityManager em) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtEncoder = jwtEncoder;
        this.jwtConfig = jwtConfig;
        this.em = em;
    }

               

    @Override
    @Transactional                                                     
    public RegisterResponse register(RegisterRequest request) {
        if (userRepository.existsByEmail(request.email()))
                                                                                    
                         
            throw new DuplicateResourceException("Email đã được sử dụng: " + request.email());

        var user = new User();
        user.setEmail(request.email());
        user.setFullName(request.fullName());
        user.setPasswordHash(passwordEncoder.encode(request.password()));                      

        user.setRole(User.UserRole.GUEST);                                                         

        return RegisterResponse.fromEntity(userRepository.save(user));
    }

            
    @Override
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW,
            isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED, timeout = 15)
    public LoginResponse login(LoginRequest request, HttpServletResponse response) {
                                                                                      
                 
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.email(), request.password()));

                                                                                 
                                                                           
        var user = userRepository.findAuthLockedByEmail(request.email())
                .orElseThrow(() -> new org.springframework.security.authentication.BadCredentialsException(
                        "Thông tin đăng nhập không hợp lệ"));
        em.refresh(user, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
        if (user.getStatus() != User.UserStatus.ACTIVE) {
            throw new org.springframework.security.authentication.LockedException("Tài khoản không hợp lệ");
        }

        String accessToken = generateAccessToken(user);
        String refreshTokenValue = generateRefreshToken(user);
                                              
        setRefreshTokenCookie(response, refreshTokenValue);
                                          

        return buildLoginResponse(user, accessToken);
    }

              
    @Override
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW,
            isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED, timeout = 15)
    public LoginResponse refresh(HttpServletRequest request, HttpServletResponse response) {
        String refreshTokenValue = extractRefreshTokenFromCookie(request);
        if (refreshTokenValue == null || refreshTokenValue.isBlank()) {
            throw new InvalidRefreshTokenException("Không tìm thấy refresh token");
        }

        String tokenHash = sha256(refreshTokenValue);
        var probe = refreshTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new InvalidRefreshTokenException("Refresh token không hợp lệ"));

        validateRefreshToken(probe);
                                                                              
                                                                                 
        var user = userRepository.findById(probe.getUserId())
                .orElseThrow(() -> new InvalidRefreshTokenException("Phiên đăng nhập không còn hợp lệ"));
        em.refresh(user, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
        if (user.getStatus() != User.UserStatus.ACTIVE) {
            throw new InvalidRefreshTokenException("Phiên đăng nhập không còn hợp lệ");
        }
        var storedToken = refreshTokenRepository.findLockedByTokenHash(tokenHash)
                .orElseThrow(() -> new InvalidRefreshTokenException("Refresh token không hợp lệ"));
        em.refresh(storedToken, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
        if (!user.getId().equals(storedToken.getUserId())) {
            throw new InvalidRefreshTokenException("Phiên đăng nhập không còn hợp lệ");
        }
        validateRefreshToken(storedToken);

        storedToken.setRevoked(true);
        refreshTokenRepository.save(storedToken);

        String newAccessToken = generateAccessToken(user);
        String newRefreshToken = generateRefreshToken(user);

        setRefreshTokenCookie(response, newRefreshToken);

        return buildLoginResponse(user, newAccessToken);
    }

    private void validateRefreshToken(RefreshToken storedToken) {
        if (storedToken.getRevoked()) {
            throw new InvalidRefreshTokenException("Refresh token đã bị thu hồi");
        }

                                                              
        if (!storedToken.getExpiresAt().isAfter(LocalDateTime.now())) {
            throw new InvalidRefreshTokenException("Refresh token đã hết hạn");
        }

    }

             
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
        clearRefreshTokenCookie(response);                                      
    }

             
    @Override
    @Transactional(readOnly = true)                                                               
    public AuthUserResponse getMe(String email) {
        return userRepository.findByEmail(email)
                .map(AuthUserResponse::fromEntity)
                .orElseThrow(() -> new ResourceNotFoundException("User not found:" + email));
    }

    private String generateAccessToken(User user) {
        Instant now = Instant.now();                                   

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
                                       
        byte[] randomBytes = new byte[32];
        secureRandom.nextBytes(randomBytes);

                                                        
        String tokenValue = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(randomBytes);

        Duration refreshTtl = Duration.ofMillis(
                jwtConfig.getRefreshTokenExpiration());

        var refreshToken = new RefreshToken();
        refreshToken.setUserId(user.getId());
        refreshToken.setTokenHash(sha256(tokenValue));                       
        refreshToken.setExpiresAt(LocalDateTime.now().plus(refreshTtl));
        refreshToken.setRevoked(false);
        refreshTokenRepository.save(refreshToken);

        return tokenValue;                                               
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
        cookie.setMaxAge(0);                                       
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
