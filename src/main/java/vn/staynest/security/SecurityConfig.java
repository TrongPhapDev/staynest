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
@EnableWebSecurity // Getter để AuthServiceImpl dùng khi set thời hạn token
@EnableMethodSecurity // Bật @PreAuthorize trên method — cần cho PARTNER/ADMIN check
public class SecurityConfig {
    private final JwtDecoder jwtDecoder; // inject từ JwtConfig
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

    // PasswordEncoder Bean — dùng BCrypt để hash password
    // AuthService dùng bean này để: hash password khi register,
    // verify password khi login
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
        // BCrypt tự động thêm "salt" ngẫu nhiên vào mỗi lần hash
        // → cùng 1 password "abc123" → mỗi lần hash ra chuỗi khác nhau
        // → an toàn hơn MD5/SHA1 vì chống rainbow table attack
    }

    // AuthenticationManager Bean
    // AuthService gọi authenticationManager.authenticate() để verify
    // username+password
    // Spring Security lo việc gọi CustomUserDetailsService +
    // PasswordEncoder.matches()
    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    // JwtAuthenticationConverter — dạy Spring cách đọc "role" từ JWT claims
    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        var grantedAuthoritiesConverter = new JwtGrantedAuthoritiesConverter();

        // Mặc định Spring đọc claim "scope" hoặc "scp"
        // Ta đổi sang đọc claim "role" (vì AuthService sẽ đặt "role" trong payload)
        grantedAuthoritiesConverter.setAuthoritiesClaimName("role");

        // Mặc định Spring thêm prefix "SCOPE_" vào giá trị claim
        // Ta đổi thành "ROLE_" để khớp với @PreAuthorize("hasRole('PARTNER')")
        grantedAuthoritiesConverter.setAuthorityPrefix("ROLE_");

        var converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(grantedAuthoritiesConverter);
        return converter;
    }

    // SecurityFilterChain — TRÁI TIM của Security Config
    // Định nghĩa toàn bộ luật: route nào cần auth, loại auth nào, session policy...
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
                // Tắt CSRF: API REST dùng JWT không cần CSRF protection
                // CSRF chỉ cần khi dùng cookie-based session (browser form submit)
                .csrf(csrf -> csrf.disable())

                // Cấu hình từng route
                .authorizeHttpRequests(auth -> auth

                        // --- PUBLIC ROUTES (không cần token) ---
                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/auth/register",
                                "/api/v1/auth/login",
                                "/api/v1/auth/refresh",
                                "/api/v1/auth/logout")
                        .permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/auth/me")
                        .hasAnyRole("GUEST", "PARTNER", "ADMIN")
                        // Mọi route dưới /api/v1/auth đều public:
                        // POST /api/v1/auth/register, POST /api/v1/auth/login, POST
                        // /api/v1/auth/refresh
                        .requestMatchers("/api/v1/admin/properties", "/api/v1/admin/properties/**")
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
                        // Khách có thể XEM chỗ nghỉ mà không cần login
                        // Nhưng POST/PUT/DELETE /api/v1/properties cần PARTNER
                        .requestMatchers(HttpMethod.POST, "/api/v1/room-types")
                        .hasAnyRole("PARTNER", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/room-types/mine")
                        .hasAnyRole("PARTNER", "ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/room-types/*")
                        .hasAnyRole("PARTNER", "ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/room-types/*")
                        .hasAnyRole("PARTNER", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/room-types/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/reviews/property/**").permitAll()

                        // Swagger UI — public để dev dễ test
                        .requestMatchers(
                                "/swagger-ui/**",
                                "/swagger-ui.html",
                                "/v3/api-docs/**")
                        .permitAll()

                        // Serve static uploaded files
                        .requestMatchers("/upload/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/partners").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/partners/*").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/partners/*").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/partners").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/partners/*").hasRole("ADMIN")
                        // --- MỌI ROUTE CÒN LẠI cần AUTHENTICATED ---
                        // anyRequest().authenticated() = mọi route không khai báo ở trên
                        // đều yêu cầu có JWT token hợp lệ
                        .anyRequest().authenticated())

                // OAuth2 Resource Server mode với JWT
                // Spring sẽ tự động:
                // 1. Đọc header "Authorization: Bearer <token>"
                // 2. Gọi JwtDecoder.decode(token) để verify
                // 3. Nếu hợp lệ → đặt Authentication vào SecurityContext
                // 4. Nếu không hợp lệ → trả về 401
                .oauth2ResourceServer(oauth2 -> oauth2
                        .authenticationEntryPoint(unauthorized)
                        .accessDeniedHandler(forbidden)
                        .jwt(jwt -> jwt
                                .decoder(jwtDecoder)
                                .jwtAuthenticationConverter(jwtAuthenticationConverter())))

                // STATELESS session — không lưu server-side session
                // Mỗi request phải mang JWT theo — đây là đặc trưng của REST API
                // Nếu để mặc định (STATEFUL) → Spring tạo HttpSession → tốn RAM

                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS));
        return http.build();
    }

}
