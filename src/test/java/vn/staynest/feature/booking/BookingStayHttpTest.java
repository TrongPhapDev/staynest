package vn.staynest.feature.booking;

import vn.staynest.feature.booking.web.BookingStayController;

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
import vn.staynest.config.UploadProperties;
import vn.staynest.exception.*;
import vn.staynest.security.SecurityConfig;
import vn.staynest.feature.booking.dto.BookingStayResponse;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(BookingStayController.class)
@Import({ SecurityConfig.class, GlobalExceptionHandler.class, UploadProperties.class })
class BookingStayHttpTest {
    @Autowired
    MockMvc mvc;
    @MockitoBean
    BookingStayService service;
    @MockitoBean
    JwtDecoder decoder;
    @MockitoBean
    AuthenticationManager manager;

    org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder call(String role, String id) {
        return post("/api/v1/bookings/" + id + "/check-in").with(authentication(UsernamePasswordAuthenticationToken
                .authenticated("operator@example.com", "test", List.of(new SimpleGrantedAuthority("ROLE_" + role)))));
    }

    org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder completeCall(String role, String id) {
        return post("/api/v1/bookings/" + id + "/complete").with(authentication(UsernamePasswordAuthenticationToken
                .authenticated("operator@example.com", "test", List.of(new SimpleGrantedAuthority("ROLE_" + role)))));
    }

    @Test
    void partnerAndAdminReachServiceWithSafeScalarResponse() throws Exception {
        when(service.checkIn(2L)).thenReturn(new BookingStayResponse(2L, 3L, "CHECKED_IN", null, null));
        for (String role : List.of("PARTNER", "ADMIN")) {
            mvc.perform(call(role, "2")).andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.status").value("CHECKED_IN"))
                    .andExpect(jsonPath("$.data.contactEmail").doesNotExist())
                    .andExpect(jsonPath("$.data.confirmedPaymentId").doesNotExist())
                    .andExpect(jsonPath("$.data.property").doesNotExist());
        }
    }

    @Test
    void guestUnknownRoleAndAnonymousAreRejectedBeforeService() throws Exception {
        mvc.perform(post("/api/v1/bookings/2/check-in")).andExpect(status().isUnauthorized());
        for (String role : List.of("GUEST", "OTHER")) {
            mvc.perform(call(role, "2")).andExpect(status().isForbidden());
        }
        verifyNoInteractions(service);
    }

    @Test
    void bodyCannotSupplyStatusOrOtherValuesAndMalformedIdIs400() throws Exception {
        for (String body : List.of("{}", "{\"status\":\"CHECKED_IN\"}", "{\"userId\":1}", "garbage")) {
            mvc.perform(call("PARTNER", "2").contentType("application/json").content(body))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(call("ADMIN", "abc")).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void serviceScopeAndStateErrorsHaveExpectedStatus() throws Exception {
        doThrow(new ResourceNotFoundException("Không tìm thấy đơn")).when(service).checkIn(2L);
        mvc.perform(call("PARTNER", "2")).andExpect(status().isNotFound());
        doThrow(new ResourceConflictException("Chưa đến giờ")).when(service).checkIn(2L);
        mvc.perform(call("ADMIN", "2")).andExpect(status().isConflict());
    }

    @Test
    void completeAllowsOnlyOperationalRolesAndReturnsSafeResponse() throws Exception {
        when(service.complete(2L)).thenReturn(new BookingStayResponse(2L, 3L, "COMPLETED", null, null));
        for (String role : List.of("PARTNER", "ADMIN")) {
            mvc.perform(completeCall(role, "2")).andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.status").value("COMPLETED"))
                    .andExpect(jsonPath("$.data.contactEmail").doesNotExist())
                    .andExpect(jsonPath("$.data.confirmedPaymentId").doesNotExist());
        }
    }

    @Test
    void completeRejectsGuestAndAnonymousBeforeService() throws Exception {
        mvc.perform(post("/api/v1/bookings/2/complete")).andExpect(status().isUnauthorized());
        for (String role : List.of("GUEST", "OTHER")) {
            mvc.perform(post("/api/v1/bookings/2/complete").with(authentication(UsernamePasswordAuthenticationToken
                    .authenticated("guest@example.com", "test", List.of(new SimpleGrantedAuthority("ROLE_" + role))))))
                    .andExpect(status().isForbidden());
        }
        verifyNoInteractions(service);
    }

    @Test
    void completeBodyAndMalformedIdAreRejected() throws Exception {
        for (String body : List.of("{}", "{\"status\":\"COMPLETED\"}", "garbage")) {
            mvc.perform(post("/api/v1/bookings/2/complete")
                    .with(authentication(UsernamePasswordAuthenticationToken.authenticated("admin@example.com", "test",
                            List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))))
                    .contentType("application/json").content(body)).andExpect(status().isBadRequest());
        }
        mvc.perform(post("/api/v1/bookings/abc/complete").with(authentication(UsernamePasswordAuthenticationToken
                .authenticated("admin@example.com", "test", List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))))))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder noShowCall(String role, String id) {
        return post("/api/v1/bookings/" + id + "/no-show").with(authentication(UsernamePasswordAuthenticationToken
                .authenticated("operator@example.com", "test", List.of(new SimpleGrantedAuthority("ROLE_" + role)))));
    }

    @Test
    void noShowReturnsSafeScalarResponseForOperationalRoles() throws Exception {
        when(service.noShow(2L)).thenReturn(new BookingStayResponse(2L, 3L, "NO_SHOW", null, null));
        for (String role : List.of("PARTNER", "ADMIN")) {
            mvc.perform(noShowCall(role, "2")).andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.status").value("NO_SHOW"))
                    .andExpect(jsonPath("$.data.contactEmail").doesNotExist())
                    .andExpect(jsonPath("$.data.refundAmount").doesNotExist())
                    .andExpect(jsonPath("$.data.property").doesNotExist());
        }
    }

    @Test
    void noShowBlocksGuestAnonymousAndClientControlledBody() throws Exception {
        mvc.perform(post("/api/v1/bookings/2/no-show")).andExpect(status().isUnauthorized());
        for (String role : List.of("GUEST", "OTHER")) {
            mvc.perform(noShowCall(role, "2")).andExpect(status().isForbidden());
        }
        for (String body : List.of("{}", "{\"status\":\"NO_SHOW\"}", "{\"reason\":\"test\"}", "garbage")) {
            mvc.perform(noShowCall("ADMIN", "2").contentType("application/json").content(body))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(noShowCall("ADMIN", "abc")).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void noShowScopeAndStateErrorsHaveExpectedStatus() throws Exception {
        doThrow(new ResourceNotFoundException("Không tìm thấy đơn")).when(service).noShow(2L);
        mvc.perform(noShowCall("PARTNER", "2")).andExpect(status().isNotFound());
        doThrow(new ResourceConflictException("Chưa đến giờ")).when(service).noShow(2L);
        mvc.perform(noShowCall("ADMIN", "2")).andExpect(status().isConflict());
    }
}
