package vn.staynest.feature.booking;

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
import vn.staynest.config.UploadProperties;
import vn.staynest.exception.*;
import vn.staynest.security.SecurityConfig;
import vn.staynest.feature.booking.dto.BookingStayResponse;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({BookingPartnerController.class, BookingAdminController.class})
@Import({ SecurityConfig.class, GlobalExceptionHandler.class, UploadProperties.class })
class BookingStayHttpTest {
    @Autowired
    MockMvc mvc;
    @MockitoBean
    BookingStayService service;
    @MockitoBean
    BookingReadService readService;
    @MockitoBean
    BookingCancellationService cancellationService;
    @MockitoBean
    JwtDecoder decoder;
    @MockitoBean
    AuthenticationManager manager;

    org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder call(String role, String id) {
        return post("/api/v1/" + (role.equals("ADMIN") ? "admin" : "partner") + "/bookings/" + id + "/check-in").with(authentication(UsernamePasswordAuthenticationToken
                .authenticated("operator@example.com", "test", List.of(new SimpleGrantedAuthority("ROLE_" + role)))));
    }

    org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder completeCall(String role, String id) {
        return post("/api/v1/" + (role.equals("ADMIN") ? "admin" : "partner") + "/bookings/" + id + "/complete").with(authentication(UsernamePasswordAuthenticationToken
                .authenticated("operator@example.com", "test", List.of(new SimpleGrantedAuthority("ROLE_" + role)))));
    }

    org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder noShowCall(String role, String id) {
        return post("/api/v1/" + (role.equals("ADMIN") ? "admin" : "partner") + "/bookings/" + id + "/no-show").with(authentication(UsernamePasswordAuthenticationToken
                .authenticated("operator@example.com", "test", List.of(new SimpleGrantedAuthority("ROLE_" + role)))));
    }

    @Test
    void partnerCanCheckIn() throws Exception {
        when(service.checkIn(10L)).thenReturn(mock(BookingStayResponse.class));
        mvc.perform(call("PARTNER", "10")).andExpect(status().isOk());
    }

    @Test
    void adminCanCheckIn() throws Exception {
        when(service.checkIn(10L)).thenReturn(mock(BookingStayResponse.class));
        mvc.perform(call("ADMIN", "10")).andExpect(status().isOk());
    }

    @Test
    void guestCannotCheckIn() throws Exception {
        mvc.perform(call("GUEST", "10")).andExpect(status().isForbidden());
    }

    @Test
    void partnerCannotUseAdminPath() throws Exception {
        mvc.perform(post("/api/v1/admin/bookings/10/check-in").with(authentication(UsernamePasswordAuthenticationToken
                .authenticated("operator@example.com", "test", List.of(new SimpleGrantedAuthority("ROLE_PARTNER"))))))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCannotUsePartnerPath() throws Exception {
        mvc.perform(post("/api/v1/partner/bookings/10/check-in").with(authentication(UsernamePasswordAuthenticationToken
                .authenticated("operator@example.com", "test", List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))))))
                .andExpect(status().isForbidden());
    }

    @Test
    void checkInRejectsBody() throws Exception {
        mvc.perform(call("PARTNER", "10").content("{\"status\":\"CONFIRMED\"}")).andExpect(status().isBadRequest());
    }

    @Test
    void partnerCanComplete() throws Exception {
        when(service.complete(10L)).thenReturn(mock(BookingStayResponse.class));
        mvc.perform(completeCall("PARTNER", "10")).andExpect(status().isOk());
    }

    @Test
    void adminCanComplete() throws Exception {
        when(service.complete(10L)).thenReturn(mock(BookingStayResponse.class));
        mvc.perform(completeCall("ADMIN", "10")).andExpect(status().isOk());
    }

    @Test
    void completeRejectsBody() throws Exception {
        mvc.perform(completeCall("PARTNER", "10").content("{\"status\":\"COMPLETED\"}")).andExpect(status().isBadRequest());
    }

    @Test
    void partnerCanNoShow() throws Exception {
        when(service.noShow(10L)).thenReturn(mock(BookingStayResponse.class));
        mvc.perform(noShowCall("PARTNER", "10")).andExpect(status().isOk());
    }

    @Test
    void adminCanNoShow() throws Exception {
        when(service.noShow(10L)).thenReturn(mock(BookingStayResponse.class));
        mvc.perform(noShowCall("ADMIN", "10")).andExpect(status().isOk());
    }

    @Test
    void noShowRejectsBody() throws Exception {
        mvc.perform(noShowCall("PARTNER", "10").content("{\"status\":\"NO_SHOW\"}")).andExpect(status().isBadRequest());
    }

    @Test
    void conflictReturns409() throws Exception {
        when(service.checkIn(10L)).thenThrow(new ResourceConflictException("Cannot check in"));
        mvc.perform(call("PARTNER", "10")).andExpect(status().isConflict());
    }

    @Test
    void notFoundReturns404() throws Exception {
        when(service.checkIn(10L)).thenThrow(new ResourceNotFoundException("Not found"));
        mvc.perform(call("PARTNER", "10")).andExpect(status().isNotFound());
    }
}
