package vn.staynest.feature.availability;

import vn.staynest.feature.availability.catalog.AvailabilityPublicController;
import vn.staynest.feature.availability.partner.AvailabilityPartnerController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import vn.staynest.config.UploadProperties;
import vn.staynest.exception.*;
import vn.staynest.feature.availability.dto.*;
import vn.staynest.security.SecurityConfig;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({ AvailabilityPartnerController.class, AvailabilityPublicController.class })
@Import({ SecurityConfig.class, GlobalExceptionHandler.class, UploadProperties.class })
class AvailabilityBulkCatalogHttpTest {
    static final String URL = "/api/v1/public/availability";
    static final String ITEM = "{\"stayDate\":\"2026-10-29\",\"totalRooms\":5,\"priceOverride\":null,\"expectedVersion\":null}";
    static final String FORM = "{\"roomTypeId\":31,\"items\":[" + ITEM + "]}";
    @Autowired
    MockMvc mvc;
    @MockitoBean
    AvailabilityService service;
    @MockitoBean
    AvailabilityCatalogService catalog;
    @MockitoBean
    JwtDecoder decoder;
    @MockitoBean
    AuthenticationManager authenticationManager;

    ResultActions asRole(MockHttpServletRequestBuilder request, String role) throws Exception {
        String token = "bulk-" + role;
        when(decoder.decode(token)).thenReturn(Jwt.withTokenValue(token).header("alg", "HS256")
                .subject("owner@example.com").claim("role", role).build());
        if (role.equals("ADMIN")) request.with(r -> { r.setRequestURI(r.getRequestURI().replace("/api/v1/partner/", "/api/v1/admin/")); return r; });
        return mvc.perform(request.header("Authorization", "Bearer " + token));
    }

    @Test
    void anonymousCalendarUsesTypedRangeAndSafeDto() throws Exception {
        var from = LocalDate.of(2026, 10, 29);
        var to = from.plusDays(2);
        when(catalog.list(31L, from, to))
                .thenReturn(List.of(new AvailabilityPublicResponse(31L, from, 0, BigDecimal.ZERO, "VND")));
        mvc.perform(get(URL).param("roomTypeId", "31").param("from", from.toString()).param("to", to.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].effectiveBasePrice").value(0))
                .andExpect(jsonPath("$.data[0].roomsAvailable").value(0))
                .andExpect(jsonPath("$.data[0].currency").value("VND"))
                .andExpect(jsonPath("$.data[0].version").doesNotExist())
                .andExpect(jsonPath("$.data[0].totalRooms").doesNotExist())
                .andExpect(jsonPath("$.data[0].reservedRooms").doesNotExist())
                .andExpect(jsonPath("$.data[0].createdAt").doesNotExist())
                .andExpect(jsonPath("$.data[0].roomType").doesNotExist());
    }

    @Test
    void publicMissingParamsAndMalformedDatesAre400() throws Exception {
        mvc.perform(get(URL)).andExpect(status().isBadRequest());
        mvc.perform(get(URL).param("roomTypeId", "31").param("from", "wrong").param("to", "2026-10-30"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(catalog);
    }

    @Test
    void adminCannotBypassPublicVisibility() throws Exception {
        when(catalog.list(any(), any(), any())).thenThrow(new ResourceNotFoundException("Không tìm thấy loại phòng"));
        asRole(get(URL).param("roomTypeId", "31").param("from", "2026-10-29").param("to", "2026-10-30"), "ADMIN")
                .andExpect(status().isNotFound());
    }

    @Test
    void mineRemainsPrivateAlongsidePublicCalendar() throws Exception {
        mvc.perform(get("/api/v1/partner/availability/mine")).andExpect(status().isUnauthorized());
        asRole(get("/api/v1/partner/availability/mine"), "GUEST").andExpect(status().isForbidden());
        verifyNoInteractions(service, catalog);
    }

    @Test
    void partnerBulkParsesNestedItemsAndReturnsArray() throws Exception {
        var expected = new BulkAvailabilityRequest(31L,
                List.of(new BulkAvailabilityRequest.Item(LocalDate.of(2026, 10, 29), 5, null, null)));
        when(service.bulk(expected)).thenReturn(List
                .of(new AvailabilityResponse(101L, 31L, LocalDate.of(2026, 10, 29), 5, 5, 0, null, 0L, null, null)));
        asRole(put("/api/v1/partner/availability" + "/bulk").contentType(MediaType.APPLICATION_JSON).content(FORM), "PARTNER")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].totalRooms").value(5)).andExpect(jsonPath("$.data[0].version").value(0));
        verify(service).bulk(expected);
    }

    @Test
    void adminMayBulkButGuestAndAnonymousCannot() throws Exception {
        asRole(put("/api/v1/partner/availability" + "/bulk").contentType(MediaType.APPLICATION_JSON).content(FORM), "ADMIN")
                .andExpect(status().isOk());
        mvc.perform(put("/api/v1/partner/availability" + "/bulk").contentType(MediaType.APPLICATION_JSON).content(FORM))
                .andExpect(status().isUnauthorized());
        asRole(put("/api/v1/partner/availability" + "/bulk").contentType(MediaType.APPLICATION_JSON).content("{"), "GUEST")
                .andExpect(status().isForbidden());
    }

    @Test
    void nestedServerFieldsAndUnknownRootFieldsAre400() throws Exception {
        for (String bad : List.of(FORM.replace("\"stayDate\":", "\"roomsAvailable\":999,\"stayDate\":"),
                FORM.replace("\"stayDate\":", "\"version\":3,\"stayDate\":"),
                FORM.replace("\"roomTypeId\":31,", "\"roomTypeId\":31,\"unknown\":1,"))) {
            asRole(put("/api/v1/partner/availability" + "/bulk").contentType(MediaType.APPLICATION_JSON).content(bad), "PARTNER")
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(service);
    }

    @Test
    void invalidNestedPayloadAndBatchSizeAre400BeforeService() throws Exception {
        for (String bad : List.of("{", "{}", "{\"roomTypeId\":31,\"items\":[]}", "{\"roomTypeId\":31,\"items\":[null]}",
                FORM.replace("\"totalRooms\":5", "\"totalRooms\":-1"),
                FORM.replace("\"expectedVersion\":null", "\"expectedVersion\":-1"),
                FORM.replace("\"priceOverride\":null", "\"priceOverride\":1.5"),
                "{\"roomTypeId\":31,\"items\":[" + String.join(",", java.util.Collections.nCopies(91, ITEM)) + "]}")) {
            asRole(put("/api/v1/partner/availability" + "/bulk").contentType(MediaType.APPLICATION_JSON).content(bad), "PARTNER")
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(service);
    }

    @Test
    void duplicateDateService400AndStale409HaveNoSqlCause() throws Exception {
        when(service.bulk(any())).thenThrow(new InvalidRequestException("Trùng ngày"));
        asRole(put("/api/v1/partner/availability" + "/bulk").contentType(MediaType.APPLICATION_JSON).content(FORM), "PARTNER")
                .andExpect(status().isBadRequest());
        doThrow(new ResourceConflictException("Hãy tải lại", new RuntimeException("secret SQL"))).when(service)
                .bulk(any());
        asRole(put("/api/v1/partner/availability" + "/bulk").contentType(MediaType.APPLICATION_JSON).content(FORM), "PARTNER")
                .andExpect(status().isConflict())
                .andExpect(content()
                        .string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("secret SQL"))));
    }

    @Test
    void wrongOwnerBulk404AndInvalidPublicRange400() throws Exception {
        when(service.bulk(any())).thenThrow(new ResourceNotFoundException("Không tìm thấy loại phòng"));
        asRole(put("/api/v1/partner/availability" + "/bulk").contentType(MediaType.APPLICATION_JSON).content(FORM), "PARTNER")
                .andExpect(status().isNotFound());
        when(catalog.list(any(), any(), any())).thenThrow(new InvalidRequestException("Range sai"));
        mvc.perform(get(URL).param("roomTypeId", "31").param("from", "2026-10-29").param("to", "2026-10-29"))
                .andExpect(status().isBadRequest());
    }
}
