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
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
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
    public SecurityFilterChain filterChain(HttpSecurity http,
            @org.springframework.beans.factory.annotation.Value("${app.security.allowed-origins:http://localhost:3000,http://127.0.0.1:3000,http://localhost:3001,http://127.0.0.1:13006}") String allowedOrigins,
            @org.springframework.beans.factory.annotation.Value("${app.security.rate-limit.enabled:false}") boolean rateLimitEnabled,
            @org.springframework.beans.factory.annotation.Value("${app.security.rate-limit.auth-per-minute:15}") int authLimit,
            @org.springframework.beans.factory.annotation.Value("${app.security.rate-limit.booking-per-minute:20}") int bookingLimit) throws Exception {
        var origins = configuredOrigins(allowedOrigins);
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
                .addFilterBefore(new RequestIdFilter(), org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(new ApiRateLimitFilter(rateLimitEnabled, authLimit, bookingLimit, jsonMapper, java.time.Clock.systemUTC()), org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(new AuthOriginFilter(origins, jsonMapper), org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter.class)

                .authorizeHttpRequests(this::authorizeRequests)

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

    static java.util.Set<String> configuredOrigins(String configured) {
        var result = new java.util.LinkedHashSet<String>();
        for (String value : configured.split(",")) {
            String origin = AuthOriginFilter.origin(value.strip(), false);
            if (origin == null) throw new IllegalArgumentException("Invalid app.security.allowed-origins");
            result.add(origin);
        }
        if (result.isEmpty()) throw new IllegalArgumentException("Origins must not be empty");
        return java.util.Set.copyOf(result);
    }

    @Bean
    public org.springframework.web.cors.CorsConfigurationSource corsConfigurationSource(
            @org.springframework.beans.factory.annotation.Value("${app.security.allowed-origins:http://localhost:3000,http://127.0.0.1:3000,http://localhost:3001,http://127.0.0.1:13006}") String origins) {
        var config = new org.springframework.web.cors.CorsConfiguration();
        config.setAllowedOrigins(java.util.List.copyOf(configuredOrigins(origins)));
        config.setAllowedMethods(java.util.List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(java.util.List.of("Authorization", "Content-Type", "Idempotency-Key", "X-Request-Id"));
        config.setExposedHeaders(java.util.List.of("X-Request-Id", "Retry-After", "X-RateLimit-Limit", "X-RateLimit-Remaining"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);
        var source = new org.springframework.web.cors.UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }

    private void authorizeRequests(
            AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry auth) {
        auth
            .requestMatchers(HttpMethod.GET, ApiPaths.ROLE_AUTH_SESSION).permitAll()
            .requestMatchers(HttpMethod.POST, ApiPaths.ROLE_AUTH_POST).permitAll()
            .requestMatchers(ApiPaths.AUTH_GUEST + "/me").hasRole("GUEST")
            .requestMatchers(ApiPaths.AUTH_PARTNER + "/me").hasRole("PARTNER")
            .requestMatchers(ApiPaths.AUTH_ADMIN + "/me").hasRole("ADMIN")
            .requestMatchers(ApiPaths.GUEST + "/**").hasRole("GUEST")
            .requestMatchers(ApiPaths.PARTNER + "/**").hasRole("PARTNER")
            .requestMatchers(ApiPaths.ADMIN + "/**").hasRole("ADMIN")
            .requestMatchers(HttpMethod.GET, ApiPaths.PUBLIC_READ).permitAll()
            .requestMatchers(HttpMethod.GET, ApiPaths.MEDIA_BINARY, ApiPaths.VNPAY_IPN).permitAll()
            .requestMatchers(ApiPaths.API_DOCUMENTATION).permitAll()
            .requestMatchers(HttpMethod.GET, "/actuator/health").permitAll()
            .requestMatchers(HttpMethod.GET, "/uploads/**").permitAll()
            .anyRequest().denyAll();
    }
}
