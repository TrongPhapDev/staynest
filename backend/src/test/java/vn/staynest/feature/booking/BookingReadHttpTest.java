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

@WebMvcTest({BookingGuestController.class, BookingPartnerController.class, BookingAdminController.class})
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
        return get(path).with(authentication(UsernamePasswordAuthenticationToken.authenticated("test@example.com",
                "test", List.of(new SimpleGrantedAuthority("ROLE_" + role)))));
    }

    @Test
    void myDefaultParametersAreWrappedAndBound() throws Exception {
        when(service.my(null, 0, 10, "createdAt,desc")).thenReturn(ResultPageDTO.of(List.of(), 0, 10, 0));
        mvc.perform(as("GUEST", "/api/v1/guest/bookings/my")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.meta.totalElements").value(0));
        verify(service).my(null, 0, 10, "createdAt,desc");
    }

    @Test
    void adminFiltersAndPropertyRouteBindCorrectly() throws Exception {
        when(service.all(4L, Booking.BookingStatus.CONFIRMED, 2, 5, "createdAt,desc")).thenReturn(ResultPageDTO.of(List.of(), 2, 5, 0));
        when(service.property(4L, null, 0, 10, "createdAt,desc", null, null, null)).thenReturn(ResultPageDTO.of(List.of(), 0, 10, 0));
        mvc.perform(as("ADMIN", "/api/v1/admin/bookings").param("propertyId", "4").param("status", "CONFIRMED")
                .param("page", "2").param("size", "5")).andExpect(status().isOk());
        verify(service).all(4L, Booking.BookingStatus.CONFIRMED, 2, 5, "createdAt,desc");
        mvc.perform(as("PARTNER", "/api/v1/partner/bookings/property/4")).andExpect(status().isOk());
        verify(service).property(4L, null, 0, 10, "createdAt,desc", null, null, null);
    }

    @Test
    void authenticationAndRoleMatchersAreNarrow() throws Exception {
        mvc.perform(get("/api/v1/guest/bookings/my")).andExpect(status().isUnauthorized());
        mvc.perform(as("GUEST", "/api/v1/admin/bookings")).andExpect(status().isForbidden());
        mvc.perform(as("GUEST", "/api/v1/partner/bookings/property/4")).andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test
    void invalidEnumAndNumbersReturn400() throws Exception {
        mvc.perform(as("GUEST", "/api/v1/guest/bookings/my").param("status", "BOGUS")).andExpect(status().isBadRequest());
        mvc.perform(as("GUEST", "/api/v1/guest/bookings/my").param("page", "bad")).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void numericDetailDoesNotConflictWithMyRoute() throws Exception {
        mvc.perform(as("GUEST", "/api/v1/guest/bookings/12")).andExpect(status().isOk());
        verify(service).detail(12L);
        verify(service, never()).my(any(), anyInt(), anyInt(), anyString());
    }
}

