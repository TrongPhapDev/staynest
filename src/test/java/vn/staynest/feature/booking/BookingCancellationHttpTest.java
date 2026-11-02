package vn.staynest.feature.booking;

import vn.staynest.feature.booking.web.BookingCancellationController;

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
import vn.staynest.exception.GlobalExceptionHandler;
import vn.staynest.security.SecurityConfig;
import vn.staynest.feature.booking.dto.CancelBookingRequest;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(BookingCancellationController.class)
@Import({ SecurityConfig.class, GlobalExceptionHandler.class, UploadProperties.class })
class BookingCancellationHttpTest {
    @Autowired
    MockMvc mvc;
    @MockitoBean
    BookingCancellationService service;
    @MockitoBean
    JwtDecoder decoder;
    @MockitoBean
    AuthenticationManager manager;

    MockHttpServletRequestBuilder call(String role, String body) {
        return post("/api/v1/bookings/7/cancel")
                .with(authentication(UsernamePasswordAuthenticationToken.authenticated("test@example.com", "test",
                        List.of(new SimpleGrantedAuthority("ROLE_" + role)))))
                .contentType(MediaType.APPLICATION_JSON).content(body);
    }

    @Test
    void authenticatedRolesReachOwnershipService() throws Exception {
        for (String role : List.of("GUEST", "PARTNER", "ADMIN")) {
            mvc.perform(call(role, "{\"reason\":\"Changed\"}")).andExpect(status().isOk());
        }
        verify(service, times(3)).cancel(7L, new CancelBookingRequest("Changed"));
    }

    @Test
    void anonymousAndWrongRoleAreRejected() throws Exception {
        mvc.perform(post("/api/v1/bookings/7/cancel").contentType(MediaType.APPLICATION_JSON)
                .content("{\"reason\":\"Changed\"}")).andExpect(status().isUnauthorized());
        mvc.perform(call("OTHER", "{\"reason\":\"Changed\"}")).andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test
    void missingBlankAndTooLongReasonAre400() throws Exception {
        for (String body : List.of("{}", "{\"reason\":null}", "{\"reason\":\" \"}",
                "{\"reason\":\"" + "a".repeat(256) + "\"}")) {
            mvc.perform(call("GUEST", body)).andExpect(status().isBadRequest());
        }
        verifyNoInteractions(service);
    }

    @Test
    void rejectsServerControlledExtraFieldsAndMalformedBody() throws Exception {
        mvc.perform(call("GUEST", "{\"reason\":\"Changed\",\"status\":\"CANCELLED\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(call("GUEST", "{")).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }
}
