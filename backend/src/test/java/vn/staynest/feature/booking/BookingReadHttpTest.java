package vn.staynest.feature.booking;

import vn.staynest.feature.booking.guest.BookingGuestController;
import vn.staynest.feature.booking.partner.BookingPartnerController;
import vn.staynest.feature.booking.admin.BookingAdminController;
import vn.staynest.feature.booking.read.BookingReadService;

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
import vn.staynest.security.SecurityConfig;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({ BookingGuestController.class, BookingPartnerController.class, BookingAdminController.class })
@Import({ SecurityConfig.class, GlobalExceptionHandler.class, UploadProperties.class })
class BookingReadHttpTest {
    @Autowired
    MockMvc mvc;
    @MockitoBean
    BookingReadService service;
    @MockitoBean
    BookingService bookingService;
    @MockitoBean
    BookingCancellationService cancellationService;
    @MockitoBean
    BookingStayService stayService;
    @MockitoBean
    JwtDecoder decoder;
    @MockitoBean
    AuthenticationManager manager;

    MockHttpServletRequestBuilder as(String role, String path) {
        if (role.equals("ADMIN") && path.startsWith("/api/v1/partner/"))
            path = path.replace("/partner/", "/admin/");
        return get(path).with(authentication(UsernamePasswordAuthenticationToken.authenticated("test@example.com",
                "test", List.of(new SimpleGrantedAuthority("ROLE_" + role)))));
    }

    @Test
    void guestCanReadOwn() throws Exception {
        when(service.my(any(), anyInt(), anyInt(), anyString())).thenReturn(ResultPageDTO.empty());
        mvc.perform(as("GUEST", "/api/v1/guest/bookings/my")).andExpect(status().isOk());
    }

    @Test
    void partnerCanReadProperty() throws Exception {
        when(service.property(anyLong(), any(), anyInt(), anyInt(), anyString())).thenReturn(ResultPageDTO.empty());
        mvc.perform(as("PARTNER", "/api/v1/partner/bookings/property/10")).andExpect(status().isOk());
    }

    @Test
    void adminCanReadAll() throws Exception {
        when(service.all(any(), any(), anyInt(), anyInt(), anyString())).thenReturn(ResultPageDTO.empty());
        mvc.perform(as("ADMIN", "/api/v1/admin/bookings")).andExpect(status().isOk());
    }

    @Test
    void adminCanReadPropertyViaAdminPath() throws Exception {
        when(service.property(anyLong(), any(), anyInt(), anyInt(), anyString())).thenReturn(ResultPageDTO.empty());
        mvc.perform(as("ADMIN", "/api/v1/admin/bookings/property/10")).andExpect(status().isOk());
    }

    @Test
    void guestCannotAccessPartner() throws Exception {
        mvc.perform(as("GUEST", "/api/v1/partner/bookings/property/10")).andExpect(status().isForbidden());
    }

    @Test
    void partnerCannotAccessAdmin() throws Exception {
        mvc.perform(as("PARTNER", "/api/v1/admin/bookings")).andExpect(status().isForbidden());
    }

    @Test
    void adminCannotAccessGuest() throws Exception {
        mvc.perform(as("ADMIN", "/api/v1/guest/bookings/my")).andExpect(status().isForbidden());
    }
}
