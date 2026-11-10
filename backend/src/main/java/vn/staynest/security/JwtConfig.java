package vn.staynest.security;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import javax.crypto.spec.SecretKeySpec;

@Configuration                                                                         
public class JwtConfig {
    @Value("${jwt.secret}")
    private String jwtSecret;

    @Value("${jwt.access-token-expiration}")
    private long accessTokenExpiration;                       

    @Value("${jwt.refresh-token-expiration}")
    private long refreshTokenExpiration;                         

                                                
                                                         
    private byte[] secretBytes() {
        if(jwtSecret==null || jwtSecret.getBytes(java.nio.charset.StandardCharsets.UTF_8).length<32)
            throw new IllegalArgumentException("JWT secret must contain at least 32 UTF-8 bytes");
        return jwtSecret.getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }

    @Bean
    public JwtEncoder jwtEncoder() {
                                                           
                                                           
        var secretKey = new SecretKeySpec(
                secretBytes(),                          
                "HmacSHA256"                           
        );

                                                               
                                                             
        var jwtSource = new ImmutableSecret<>(secretKey);

                                                                  
        return new NimbusJwtEncoder(jwtSource);
    }

                                                            
                                                              
                                                                            
    @Bean
    public JwtDecoder jwtDecoder() {
        var secretKey = new SecretKeySpec(
                secretBytes(),
                "HmacSHA256");

                                                                                
        return NimbusJwtDecoder
                .withSecretKey(secretKey)
                .macAlgorithm(MacAlgorithm.HS256)                            
                .build();
    }

                                                            
    public long getAccessTokenExpiration() {
        return accessTokenExpiration;
    }

    public long getRefreshTokenExpiration() {
        return refreshTokenExpiration;
    }

}
