package vn.staynest.feature.payment;

import vn.staynest.feature.payment.guest.PaymentHistoryGuestController;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.*;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import vn.staynest.config.UploadProperties;
import vn.staynest.dto.ResultPageDTO;
import vn.staynest.exception.GlobalExceptionHandler;
import vn.staynest.feature.booking.Booking;
import vn.staynest.feature.payment.dto.PaymentHistoryResponse;
import vn.staynest.security.SecurityConfig;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(PaymentHistoryGuestController.class)
@Import({ SecurityConfig.class, GlobalExceptionHandler.class, UploadProperties.class })
class PaymentHistoryHttpTest {
    @Autowired
    MockMvc mvc;
    @MockitoBean
    PaymentHistoryService service;
    @MockitoBean
    JwtDecoder decoder;
    @MockitoBean
    AuthenticationManager manager;

    MockHttpServletRequestBuilder call(String role) {
        return get("/api/v1/" + role.toLowerCase() + "/payments/booking/7").with(authentication(UsernamePasswordAuthenticationToken
                .authenticated("test@example.com", "test", List.of(new SimpleGrantedAuthority("ROLE_" + role)))));
    }

    @Test
    void defaultParametersAndEmptyHistoryUseApiWrapper() throws Exception {
        when(service.history(7L, 0, 10, "id,desc")).thenReturn(new PaymentHistoryResponse(7L,
                Booking.BookingStatus.PENDING, null, null, ResultPageDTO.of(List.of(), 0, 10, 0)));
        mvc.perform(call("GUEST")).andExpect(status().isOk()).andExpect(jsonPath("$.statusCode").value(200))
                .andExpect(jsonPath("$.data.bookingId").value(7))
                .andExpect(jsonPath("$.data.attempts.meta.totalElements").value(0))
                .andExpect(jsonPath("$.data.attempts.content").isEmpty());
        verify(service).history(7L, 0, 10, "id,desc");
    }

    @Test
    void paginationParametersBindWithoutAffectingPostInitiateRoute() throws Exception {
        mvc.perform(call("PARTNER").param("page", "2").param("size", "5").param("sort", "id,desc"))
                .andExpect(status().isOk());
        verify(service).history(7L, 2, 5, "id,desc");
        mvc.perform(call("ADMIN")).andExpect(status().isOk());
        verify(service).history(7L, 0, 10, "id,desc");
    }

    @Test
    void anonymousAndUnknownRoleAreRejectedBeforeService() throws Exception {
        mvc.perform(get("/api/v1/guest/payments/booking/7")).andExpect(status().isUnauthorized());
        mvc.perform(call("OTHER")).andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test
    void invalidNumberIs400BeforeService() throws Exception {
        mvc.perform(call("GUEST").param("page", "bad")).andExpect(status().isBadRequest());
        mvc.perform(call("GUEST").param("size", "bad")).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }
}
