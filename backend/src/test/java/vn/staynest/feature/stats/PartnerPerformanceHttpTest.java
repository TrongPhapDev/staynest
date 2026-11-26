package vn.staynest.feature.stats;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import vn.staynest.config.UploadProperties;
import vn.staynest.exception.GlobalExceptionHandler;
import vn.staynest.exception.InvalidRequestException;
import vn.staynest.feature.booking.Booking.BookingStatus;
import vn.staynest.security.SecurityConfig;

@WebMvcTest(PartnerPerformanceController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class, UploadProperties.class})
class PartnerPerformanceHttpTest {
    @Autowired MockMvc mvc;
    @MockitoBean PartnerPerformance performance;
    @MockitoBean JwtDecoder decoder;
    @MockitoBean AuthenticationManager manager;

    private MockHttpServletRequestBuilder call(String role) {
        return get("/api/v1/partner/properties/11/performance")
                .param("from", "2026-11-01")
                .param("to", "2026-11-26")
                .with(
                        authentication(
                                UsernamePasswordAuthenticationToken.authenticated(
                                        "partner@example.com",
                                        "test",
                                        List.of(new SimpleGrantedAuthority("ROLE_" + role)))));
    }

    @Test
    void partnerGetsPerformanceReport() throws Exception {
        LocalDate d = LocalDate.of(2026, 11, 26);
        var report =
                new PartnerPerformance.Report(
                        "Sóng Xanh Villa",
                        d,
                        2L,
                        10L,
                        1L,
                        0L,
                        5L,
                        new BigDecimal("12000000"),
                        new BigDecimal("10000000"),
                        new BigDecimal("2400000"),
                        Map.of(BookingStatus.CONFIRMED, 3L),
                        List.of(
                                new PartnerPerformance.Day(
                                        d, 1L, new BigDecimal("2400000"), 10L, 2L)));
        when(performance.report(eq(11L), any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(report);

        mvc.perform(call("PARTNER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.propertyName").value("Sóng Xanh Villa"))
                .andExpect(jsonPath("$.data.sales").value(12000000))
                .andExpect(jsonPath("$.data.received").value(10000000))
                .andExpect(jsonPath("$.data.roomNights").value(5))
                .andExpect(jsonPath("$.data.averageNight").value(2400000))
                .andExpect(jsonPath("$.data.days[0].held").value(2));
    }

    @Test
    void anonymousAndNonPartnerRolesAreBlockedBeforeService() throws Exception {
        mvc.perform(
                        get("/api/v1/partner/properties/11/performance")
                                .param("from", "2026-11-01")
                                .param("to", "2026-11-26"))
                .andExpect(status().isUnauthorized());
        for (String role : List.of("GUEST", "ADMIN", "OTHER")) {
            mvc.perform(call(role)).andExpect(status().isForbidden());
        }
        verifyNoInteractions(performance);
    }

    @Test
    void missingParamsOrInvalidRangeReturn400() throws Exception {
        mvc.perform(
                        get("/api/v1/partner/properties/11/performance")
                                .with(
                                        authentication(
                                                UsernamePasswordAuthenticationToken.authenticated(
                                                        "partner@example.com",
                                                        "test",
                                                        List.of(
                                                                new SimpleGrantedAuthority(
                                                                        "ROLE_PARTNER"))))))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(performance);

        doThrow(new InvalidRequestException("Khoảng báo cáo phải từ 1 đến 90 ngày"))
                .when(performance)
                .report(eq(11L), any(LocalDate.class), any(LocalDate.class));
        mvc.perform(call("PARTNER")).andExpect(status().isBadRequest());
    }
}
