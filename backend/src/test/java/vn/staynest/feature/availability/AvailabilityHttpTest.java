package vn.staynest.feature.availability;

import vn.staynest.feature.availability.partner.AvailabilityPartnerController;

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

@WebMvcTest(AvailabilityPartnerController.class)
@Import({ SecurityConfig.class, GlobalExceptionHandler.class, UploadProperties.class })
class AvailabilityHttpTest {
    static final String URL = "/api/v1/partner/availability";
    static final String FORM = """
            {"roomTypeId":31,"stayDate":"2026-10-27","totalRooms":10,"priceOverride":null,"expectedVersion":null}
            """;
    @Autowired
    MockMvc mvc;
    @MockitoBean
    AvailabilityService service;
    @MockitoBean
    JwtDecoder decoder;
    @MockitoBean
    AuthenticationManager authenticationManager;

    ResultActions asRole(MockHttpServletRequestBuilder request, String role) throws Exception {
        String token = "inventory-" + role;
        when(decoder.decode(token)).thenReturn(Jwt.withTokenValue(token).header("alg", "HS256")
                .subject("owner@example.com").claim("role", role).build());
        if (role.equals("ADMIN")) request.with(r -> { r.setRequestURI(r.getRequestURI().replace("/api/v1/partner/", "/api/v1/admin/")); return r; });
        return mvc.perform(request.header("Authorization", "Bearer " + token));
    }

    AvailabilityResponse response() {
        return new AvailabilityResponse(101L, 31L, LocalDate.of(2026, 10, 27), 10, 7, 3, null, 3L, null, null);
    }

    @Test
    void partnerUpsertParsesDateAndReturnsServerCountsVersion() throws Exception {
        var request = new UpsertAvailabilityRequest(31L, LocalDate.of(2026, 10, 27), 10, null, null);
        when(service.upsert(request)).thenReturn(response());
        asRole(post(URL).contentType(MediaType.APPLICATION_JSON).content(FORM), "PARTNER").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalRooms").value(10))
                .andExpect(jsonPath("$.data.roomsAvailable").value(7))
                .andExpect(jsonPath("$.data.reservedRooms").value(3)).andExpect(jsonPath("$.data.version").value(3))
                .andExpect(jsonPath("$.data.roomType").doesNotExist());
        verify(service).upsert(request);
    }

    @Test
    void adminCanUpsertAndInspectTypedRange() throws Exception {
        asRole(post(URL).contentType(MediaType.APPLICATION_JSON).content(FORM), "ADMIN").andExpect(status().isOk());
        var from = LocalDate.of(2026, 10, 27);
        var to = from.plusDays(2);
        when(service.listMine(31L, from, to)).thenReturn(List.of(response()));
        asRole(get(URL + "/mine").param("roomTypeId", "31").param("from", from.toString()).param("to", to.toString()),
                "ADMIN")
                .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].stayDate").value(from.toString()));
        verify(service).listMine(31L, from, to);
    }

    @Test
    void anonymousAndGuestCannotReachEitherRoute() throws Exception {
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(FORM))
                .andExpect(status().isUnauthorized());
        mvc.perform(get(URL + "/mine")).andExpect(status().isUnauthorized());
        asRole(post(URL).contentType(MediaType.APPLICATION_JSON).content("{"), "GUEST")
                .andExpect(status().isForbidden());
        asRole(get(URL + "/mine"), "GUEST").andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test
    void serverManagedAndUnknownFieldsAreRejected() throws Exception {
        for (String field : List.of("\"roomsAvailable\":999", "\"version\":3", "\"reservedRooms\":0",
                "\"unknown\":1")) {
            String bad = FORM.replace("\"roomTypeId\":31,", "\"roomTypeId\":31," + field + ",");
            asRole(post(URL).contentType(MediaType.APPLICATION_JSON).content(bad), "PARTNER")
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(service);
    }

    @Test
    void missingMalformedOrOutOfBoundsPayloadIs400() throws Exception {
        for (String bad : List.of("{", "{}", FORM.replace("2026-10-27", "not-date"),
                FORM.replace("\"totalRooms\":10", "\"totalRooms\":-1"),
                FORM.replace("\"roomTypeId\":31", "\"roomTypeId\":0"),
                FORM.replace("\"priceOverride\":null", "\"priceOverride\":1.5"),
                FORM.replace("\"priceOverride\":null", "\"priceOverride\":-1"),
                FORM.replace("\"expectedVersion\":null", "\"expectedVersion\":-1"))) {
            asRole(post(URL).contentType(MediaType.APPLICATION_JSON).content(bad), "PARTNER")
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(service);
    }

    @Test
    void missingRangeParametersAndInvalidQueryDateAre400() throws Exception {
        asRole(get(URL + "/mine").param("roomTypeId", "31"), "PARTNER").andExpect(status().isBadRequest());
        asRole(get(URL + "/mine").param("roomTypeId", "31").param("from", "2026-02-30").param("to", "2026-10-29"),
                "PARTNER")
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void staleVersionOrReservedConflictIs409WithoutSqlCause() throws Exception {
        when(service.upsert(any()))
                .thenThrow(new ResourceConflictException("Hãy tải lại", new RuntimeException("secret SQL")));
        asRole(post(URL).contentType(MediaType.APPLICATION_JSON).content(FORM), "PARTNER")
                .andExpect(status().isConflict())
                .andExpect(content()
                        .string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("secret SQL"))));
    }

    @Test
    void pastDateFromServiceMapsTo400() throws Exception {
        when(service.upsert(any())).thenThrow(new InvalidRequestException("Ngày quá khứ"));
        asRole(post(URL).contentType(MediaType.APPLICATION_JSON).content(FORM), "PARTNER")
                .andExpect(status().isBadRequest());
    }

    @Test
    void otherOwnerIs404AndCurrentLockedActor403() throws Exception {
        when(service.upsert(any())).thenThrow(new ResourceNotFoundException("Không tìm thấy loại phòng"));
        asRole(post(URL).contentType(MediaType.APPLICATION_JSON).content(FORM), "PARTNER")
                .andExpect(status().isNotFound());
        doThrow(new org.springframework.security.access.AccessDeniedException("locked")).when(service).upsert(any());
        asRole(post(URL).contentType(MediaType.APPLICATION_JSON).content(FORM), "PARTNER")
                .andExpect(status().isForbidden());
    }

    @Test
    void rangeCanBeEmptyWithoutSynthesizedInventory() throws Exception {
        when(service.listMine(any(), any(), any())).thenReturn(List.of());
        asRole(get(URL + "/mine").param("roomTypeId", "31").param("from", "2026-10-27").param("to", "2026-10-28"),
                "PARTNER")
                .andExpect(status().isOk()).andExpect(jsonPath("$.data").isEmpty());
    }
}
