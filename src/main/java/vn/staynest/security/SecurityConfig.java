package vn.staynest.security;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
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
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity // Getter để AuthServiceImpl dùng khi set thời hạn token
@EnableMethodSecurity // Bật @PreAuthorize trên method — cần cho PARTNER/ADMIN check
public class SecurityConfig {
    private final JwtDecoder jwtDecoder; // inject từ JwtConfig

    public SecurityConfig(JwtDecoder jwtDecoder) {
        this.jwtDecoder = jwtDecoder;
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
        http
                // ⑨ Tắt CSRF: API REST dùng JWT không cần CSRF protection
                // CSRF chỉ cần khi dùng cookie-based session (browser form submit)
                .csrf(csrf -> csrf.disable())

                // ⑩ Cấu hình từng route
                .authorizeHttpRequests(auth -> auth

                        // --- PUBLIC ROUTES (không cần token) ---
                        .requestMatchers("/api/v1/auth/**").permitAll()
                        // Mọi route dưới /api/v1/auth đều public:
                        // POST /api/v1/auth/register, POST /api/v1/auth/login, POST
                        // /api/v1/auth/refresh
                        .requestMatchers(HttpMethod.GET, "/api/v1/properties/**").permitAll()
                        // Khách có thể XEM chỗ nghỉ mà không cần login
                        // Nhưng POST/PUT/DELETE /api/v1/properties cần PARTNER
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

                        // --- MỌI ROUTE CÒN LẠI cần AUTHENTICATED ---
                        // ⑪ anyRequest().authenticated() = mọi route không khai báo ở trên
                        // đều yêu cầu có JWT token hợp lệ
                        .anyRequest().authenticated())

                // ⑫ OAuth2 Resource Server mode với JWT
                // Spring sẽ tự động:
                // 1. Đọc header "Authorization: Bearer <token>"
                // 2. Gọi JwtDecoder.decode(token) để verify
                // 3. Nếu hợp lệ → đặt Authentication vào SecurityContext
                // 4. Nếu không hợp lệ → trả về 401
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt
                                .decoder(jwtDecoder)
                                .jwtAuthenticationConverter(jwtAuthenticationConverter())))

                // ⑬ STATELESS session — không lưu server-side session
                // Mỗi request phải mang JWT theo — đây là đặc trưng của REST API
                // Nếu để mặc định (STATEFUL) → Spring tạo HttpSession → tốn RAM

                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS));
        return http.build();
    }

}
