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

                                                
                                                         
    @Bean
    public JwtEncoder jwtEncoder() {
                                                           
                                                           
        var secretKey = new SecretKeySpec(
                jwtSecret.getBytes(),                          
                "HmacSHA256"                           
        );

                                                               
                                                             
        var jwtSource = new ImmutableSecret<>(secretKey);

                                                                  
        return new NimbusJwtEncoder(jwtSource);
    }

                                                            
                                                              
                                                                            
    @Bean
    public JwtDecoder jwtDecoder() {
        var secretKey = new SecretKeySpec(
                jwtSecret.getBytes(),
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
