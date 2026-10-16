package vn.staynest.security;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import javax.crypto.spec.SecretKeySpec;

@Configuration // Đây là class cấu hình — Spring sẽ scan và khởi tạo các bean trong nay
public class JwtConfig {
    @Value("${jwt.secret}")
    private String jwtSecret;

    @Value("${jwt.access-token-expiration}")
    private long accessTokenExpiration; // 900000 ms = 15 phút

    @Value("${jwt.refresh-token-expiration}")
    private long refreshTokenExpiration; // 259200000 ms = 3 ngày

    // JwtEncoder — dùng để KÝ (sign) và TẠO JWT
    // Được inject vào AuthServiceImpl để tạo accessToken
    @Bean
    public JwtEncoder jwtEncoder() {
        // SecretKeySpec: tạo symmetric key từ chuỗi secret
        // "HmacSHA256" — thuật toán HS256 (HMAC + SHA-256)
        var secretKey = new SecretKeySpec(
                jwtSecret.getBytes(), // chuyển String → byte[]
                "HmacSHA256" // tên thuật toán Java cần
        );

        // ImmutableSecret: wrapper bọc key lại thành JWKSource
        // JWKSource = JSON Web Key Source (format chuẩn JWT)
        var jwtSource = new ImmutableSecret<>(secretKey);

        // NimbusJwtEncoder là implementation chuẩn của JwtEncoder
        return new NimbusJwtEncoder(jwtSource);
    }

    // JwtDecoder — dùng để VERIFY (xác thực) và GIẢI MÃ JWT
    // Spring Security OAuth2 Resource Server sẽ dùng Bean này
    // để tự động filter mỗi request có header Authorization: Bearer <token>
    @Bean
    public JwtDecoder jwtDecoder() {
        var secretKey = new SecretKeySpec(
                jwtSecret.getBytes(),
                "HmacSHA256");

        // NimbusJwtDecoder với HMAC: verify chữ ký + check thời hạn (exp claim)
        return NimbusJwtDecoder
                .withSecretKey(secretKey)
                .macAlgorithm(MacAlgorithm.HS256) // phải khớp với JwtEncoder
                .build();
    }

    // Getter để AuthServiceImpl dùng khi set thời hạn token
    public long getAccessTokenExpiration() {
        return accessTokenExpiration;
    }

    public long getRefreshTokenExpiration() {
        return refreshTokenExpiration;
    }

}
