package vn.staynest.feature.payment;

import vn.staynest.feature.payment.guest.PaymentInitiationGuestController;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.*;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import vn.staynest.config.UploadProperties;
import vn.staynest.exception.*;
import vn.staynest.security.SecurityConfig;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(PaymentInitiationGuestController.class)
@Import({ SecurityConfig.class, GlobalExceptionHandler.class, UploadProperties.class })
class PaymentInitiationHttpTest {
    @Autowired
    MockMvc mvc;
    @MockitoBean
    PaymentInitiationService service;
    @MockitoBean
    JwtDecoder decoder;
    @MockitoBean
    AuthenticationManager manager;

    MockHttpServletRequestBuilder call(String role) {
        return post("/api/v1/guest/payments")
                .with(authentication(UsernamePasswordAuthenticationToken.authenticated("test@example.com", "test",
                        List.of(new SimpleGrantedAuthority("ROLE_" + role)))))
                .contentType(MediaType.APPLICATION_JSON).header("Idempotency-Key", "key")
                .content("{\"bookingId\":1,\"paymentMethod\":\"VNPAY\"}");
    }

    @Test
    void resumeRequiresLoginAndUsesExistingPaymentWithoutNewKey() throws Exception {
        when(service.resume(5L)).thenReturn(new PaymentInitiationService.Result(200, null));
        mvc.perform(post("/api/v1/guest/payments/booking/5/resume").with(authentication(
                UsernamePasswordAuthenticationToken.authenticated("guest", "test", List.of(new SimpleGrantedAuthority("ROLE_GUEST"))))))
                .andExpect(status().isOk());
        mvc.perform(post("/api/v1/guest/payments/booking/5/resume")).andExpect(status().isUnauthorized());
        verify(service).resume(5L);
        verify(service, never()).initiate(any(), anyString());
    }

    @Test
    void createdReplayAndUncertainResponsesHaveMatchingWrapperStatus() throws Exception {
        for (int status : List.of(201, 200, 202)) {
            when(service.initiate(any(), anyString())).thenReturn(new PaymentInitiationService.Result(status, null));
            mvc.perform(call("GUEST")).andExpect(status().is(status)).andExpect(jsonPath("$.statusCode").value(status));
        }
    }

    @Test
    void onlyGuestCanInitiateAndOtherRolesAreRejected() throws Exception {
        when(service.initiate(any(), anyString())).thenReturn(new PaymentInitiationService.Result(200, null));
        for (String role : List.of("PARTNER", "ADMIN")) {
            mvc.perform(call(role)).andExpect(status().isForbidden());
        }
        mvc.perform(call("OTHER")).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/guest/payments")).andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    @Test
    void missingHeaderInvalidBodyAndClientControlledMoneyAre400() throws Exception {
        mvc.perform(post("/api/v1/guest/payments")
                .with(authentication(UsernamePasswordAuthenticationToken.authenticated("t", "t",
                        List.of(new SimpleGrantedAuthority("ROLE_GUEST")))))
                .contentType(MediaType.APPLICATION_JSON).content("{\"bookingId\":1,\"paymentMethod\":\"VNPAY\"}"))
                .andExpect(status().isBadRequest());
        for (String body : List.of("{}", "{\"bookingId\":0,\"paymentMethod\":\"VNPAY\"}",
                "{\"bookingId\":1,\"paymentMethod\":\"BOGUS\"}",
                "{\"bookingId\":1,\"paymentMethod\":\"VNPAY\",\"amount\":1}")) {
            mvc.perform(call("GUEST").content(body)).andExpect(status().isBadRequest());
        }
        verifyNoInteractions(service);
    }

    @Test
    void activeConflictReturnsScopedActivePaymentIdAndUnavailableIs503() throws Exception {
        when(service.initiate(any(), anyString())).thenThrow(new ActivePaymentConflictException(8L));
        mvc.perform(call("GUEST")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.data.activePaymentId").value(8));
        doThrow(new PaymentUnavailableException()).when(service).initiate(any(), anyString());
        mvc.perform(call("GUEST")).andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.statusCode").value(503));
    }
}
