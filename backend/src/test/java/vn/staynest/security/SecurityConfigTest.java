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
@ActiveProfiles("test")                                             
class SecurityConfigTest {

    @Autowired
    MockMvc mockMvc;

    @Test
    void publicAuthRoute_khongCanToken() throws Exception {
                                                                                   
                                                                 
                                                                             
        mockMvc.perform(post("/api/v1/auth/guest/login"))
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
        mockMvc.perform(get("/api/v1/admin/bookings"))
                .andExpect(status().isUnauthorized());
    }
}
