package vn.staynest.feature.cancellationpolicy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

// TODO: thêm test cases khi Controller xong
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CancellationPolicyControllerIntegrationTest {

    @Autowired
    MockMvc mockMvc;

    @Test
    void placeholder() {
        // Chưa implement — viết test khi code controller xong
    }
}
