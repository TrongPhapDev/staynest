package vn.staynest.feature.booking;

import vn.staynest.feature.booking.guest.BookingGuestController;
import vn.staynest.feature.booking.admin.BookingAdminController;
import vn.staynest.feature.booking.read.BookingReadService;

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

@WebMvcTest({BookingGuestController.class, BookingAdminController.class})
@Import({ SecurityConfig.class, GlobalExceptionHandler.class, UploadProperties.class })
class BookingCancellationHttpTest {
    @Autowired
    MockMvc mvc;
    @MockitoBean
    BookingCancellationService service;
    @MockitoBean
    BookingService bookingService;
    @MockitoBean
    BookingReadService readService;
    @MockitoBean
    BookingStayService stayService;
    @MockitoBean
    JwtDecoder decoder;
    @MockitoBean
    AuthenticationManager manager;

    MockHttpServletRequestBuilder as(String role, String path, String reason) {
        return post(path).with(authentication(UsernamePasswordAuthenticationToken.authenticated("test@example.com",
                "test", List.of(new SimpleGrantedAuthority("ROLE_" + role)))))
                .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"" + reason + "\"}");
    }

    @Test
    void guestCanCancelOwnBooking() throws Exception {
        mvc.perform(as("GUEST", "/api/v1/guest/bookings/1/cancel", "Changed plans"))
                .andExpect(status().isOk());
    }

    @Test
    void adminCanCancelAnyBooking() throws Exception {
        mvc.perform(as("ADMIN", "/api/v1/admin/bookings/1/cancel", "Policy violation"))
                .andExpect(status().isOk());
    }

    @Test
    void guestCannotCallAdminEndpoint() throws Exception {
        mvc.perform(as("GUEST", "/api/v1/admin/bookings/1/cancel", "test"))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCannotCallGuestEndpoint() throws Exception {
        mvc.perform(as("ADMIN", "/api/v1/guest/bookings/1/cancel", "test"))
                .andExpect(status().isForbidden());
    }

    @Test
    void partnerCannotCancel() throws Exception {
        mvc.perform(as("PARTNER", "/api/v1/guest/bookings/1/cancel", "test"))
                .andExpect(status().isForbidden());
    }

    @Test
    void validationFailsOnBlankReason() throws Exception {
        mvc.perform(as("GUEST", "/api/v1/guest/bookings/1/cancel", ""))
                .andExpect(status().isBadRequest());
    }
}
