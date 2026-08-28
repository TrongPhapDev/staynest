package vn.staynest.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test") // dùng application-test.yml (DB test riêng)
class SecurityConfigTest {

    @Autowired
    MockMvc mockMvc;

    @Test
    void publicAuthRoute_khongCanToken() throws Exception {
        // Route /api/v1/auth/** là public → Security KHÔNG chặn → không ra 401/403
        // GlobalExceptionHandler trả 500 khi không có Controller
        // Điều quan trọng: KHÔNG phải 401 (Unauthorized) hay 403 (Forbidden)
        mockMvc.perform(post("/api/v1/auth/login"))
                .andExpect(result -> {
                    int status = result.getResponse().getStatus();
                    org.junit.jupiter.api.Assertions.assertNotEquals(401, status,
                            "Route public không được trả 401");
                    org.junit.jupiter.api.Assertions.assertNotEquals(403, status,
                            "Route public không được trả 403");
                });
    }

    @Test
    void protectedRoute_khongCoToken_tra401() throws Exception {
        mockMvc.perform(get("/api/v1/bookings"))
                .andExpect(status().isUnauthorized());
    }
}
