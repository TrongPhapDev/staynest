package vn.staynest.security;

import org.springframework.context.annotation.Configuration;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.http.MediaType;
import jakarta.servlet.http.HttpServletResponse;
import tools.jackson.databind.json.JsonMapper;
import vn.staynest.dto.ApiResponse;

@Configuration
@EnableWebSecurity                                                         
@EnableMethodSecurity                                                               
public class SecurityConfig {
    private final JwtDecoder jwtDecoder;                       
    private final JsonMapper jsonMapper;

    public SecurityConfig(JwtDecoder jwtDecoder, JsonMapper jsonMapper) {
        this.jwtDecoder = jwtDecoder;
        this.jsonMapper = jsonMapper;
    }

    private void writeSecurityError(HttpServletResponse response, HttpStatus status,
            String message) throws IOException {
        response.setStatus(status.value());
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        jsonMapper.writeValue(response.getOutputStream(), ApiResponse.error(status.value(), message));
    }

                                                          
                                                                
                                
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
                                                                 
                                                                       
                                                               
    }

                                 
                                                                     
                        
                                                             
                                
    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

                                                                            
    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        var grantedAuthoritiesConverter = new JwtGrantedAuthoritiesConverter();

                                                       
                                                                                    
        grantedAuthoritiesConverter.setAuthoritiesClaimName("role");

                                                                 
                                                                               
        grantedAuthoritiesConverter.setAuthorityPrefix("ROLE_");

        var converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(grantedAuthoritiesConverter);
        return converter;
    }

                                                         
                                                                                    
    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        AuthenticationEntryPoint unauthorized = (request, response, ex) -> {
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
            writeSecurityError(response, HttpStatus.UNAUTHORIZED, "Bạn cần đăng nhập để truy cập");
        };
        AccessDeniedHandler forbidden = (request, response, ex) -> writeSecurityError(response, HttpStatus.FORBIDDEN,
                "Bạn không có quyền truy cập");
        http

                .cors(Customizer.withDefaults())
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(unauthorized)
                        .accessDeniedHandler(forbidden))
                                                                        
                                                                                   
                .csrf(csrf -> csrf.disable())

                                      
                .authorizeHttpRequests(auth -> auth

                                                                  
                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/auth/register",
                                "/api/v1/auth/login",
                                "/api/v1/auth/refresh",
                                "/api/v1/auth/logout")
                        .permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/auth/me")
                        .hasAnyRole("GUEST", "PARTNER", "ADMIN")
                                                                  
                                                                                    
                                               
                        .requestMatchers("/api/v1/admin/**")
                        .hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/properties/*")
                        .hasAnyRole("PARTNER", "ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/properties/*")
                        .hasAnyRole("PARTNER", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/v1/properties/*/submit", "/api/v1/properties/*/deactivate")
                        .hasAnyRole("PARTNER", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/v1/properties")
                        .hasAnyRole("PARTNER", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/properties/mine", "/api/v1/properties/mine/**")
                        .hasAnyRole("PARTNER", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/properties/**").permitAll()
                                                                       
                                                                               
                                                                                  
                        .requestMatchers(HttpMethod.GET,
                                "/api/v1/room-types/mine", "/api/v1/rate-plans/mine", "/api/v1/availability/mine")
                        .hasAnyRole("PARTNER", "ADMIN")
                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/room-types", "/api/v1/rate-plans", "/api/v1/availability")
                        .hasAnyRole("PARTNER", "ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/room-types/*", "/api/v1/rate-plans/*")
                        .hasAnyRole("PARTNER", "ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/room-types/*", "/api/v1/rate-plans/*")
                        .hasAnyRole("PARTNER", "ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/availability/bulk")
                        .hasAnyRole("PARTNER", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/room-types/**",
                                "/api/v1/rate-plans/**", "/api/v1/availability")
                        .permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/reviews/property/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/cancellation-policies/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/cancellation-policies").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/cancellation-policies/*").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/cancellation-policies/*").hasRole("ADMIN")

                                                             
                        .requestMatchers(
                                "/swagger-ui/**",
                                "/swagger-ui.html",
                                "/v3/api-docs/**")
                        .permitAll()

                                                      
                        .requestMatchers("/upload/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/partners").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/partners/*").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/partners/*").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/partners").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/partners/*").hasRole("ADMIN")
                                                                      
                                                                                         
                                                          
                        .anyRequest().authenticated())

                                                      
                                     
                                                                
                                                            
                                                                         
                                                   
                .oauth2ResourceServer(oauth2 -> oauth2
                        .authenticationEntryPoint(unauthorized)
                        .accessDeniedHandler(forbidden)
                        .jwt(jwt -> jwt
                                .decoder(jwtDecoder)
                                .jwtAuthenticationConverter(jwtAuthenticationConverter())))

                                                                    
                                                                                 
                                                                                

                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS));
        return http.build();
    }

}
