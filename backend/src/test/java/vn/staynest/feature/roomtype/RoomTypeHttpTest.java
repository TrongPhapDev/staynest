package vn.staynest.feature.roomtype;

import vn.staynest.feature.roomtype.partner.RoomTypePartnerController;

import java.math.BigDecimal;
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
import vn.staynest.dto.ResultPageDTO;
import vn.staynest.exception.*;
import vn.staynest.feature.roomtype.dto.*;
import vn.staynest.security.SecurityConfig;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(RoomTypePartnerController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class, UploadProperties.class})
class RoomTypeHttpTest {
    static final String URL = "/api/v1/partner/room-types";
    static final String FORM = """
        {"propertyId":19,"name":"Double room","description":null,"maxAdults":2,"maxChildren":0,
         "basePrice":500000,"status":"ACTIVE"}
        """;
    @Autowired MockMvc mvc;
    @MockitoBean RoomTypeService service;
    @MockitoBean JwtDecoder decoder;
    @MockitoBean AuthenticationManager authenticationManager;

    ResultActions asRole(MockHttpServletRequestBuilder request, String role) throws Exception {
        String token = "room-" + role;
        when(decoder.decode(token)).thenReturn(Jwt.withTokenValue(token).header("alg", "HS256")
                .subject("partner@example.com").claim("role", role).build());
        if (role.equals("ADMIN")) request.with(r -> { r.setRequestURI(r.getRequestURI().replace("/api/v1/partner/", "/api/v1/admin/")); return r; });
        return mvc.perform(request.header("Authorization", "Bearer " + token));
    }
    RoomTypeResponse response() {
        return new RoomTypeResponse(31L, 19L, "Double room", null, 2, 0, new BigDecimal("500000"), "ACTIVE", null, null);
    }
    @Test void partnerCreateReturns201AndScalarResponse() throws Exception {
        var expected = new CreateRoomTypeRequest(19L, "Double room", null, 2, 0, new BigDecimal("500000"), RoomType.RoomStatus.ACTIVE);
        when(service.create(expected)).thenReturn(response());
        asRole(post(URL).contentType(MediaType.APPLICATION_JSON).content(FORM), "PARTNER")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.data.id").value(31))
                .andExpect(jsonPath("$.data.propertyId").value(19)).andExpect(jsonPath("$.data.basePrice").value(500000))
                .andExpect(jsonPath("$.data.property").doesNotExist()).andExpect(jsonPath("$.data.partner").doesNotExist())
                .andExpect(jsonPath("$.data.passwordHash").doesNotExist());
        verify(service).create(expected);
    }
    @Test void mineRequiresPropertyAndDefaultsPage() throws Exception {
        when(service.listMine(19L, 0, 10)).thenReturn(ResultPageDTO.of(List.of(response()), 0, 10, 1));
        asRole(get(URL + "/mine").param("propertyId", "19"), "PARTNER").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.meta.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].id").value(31));
        verify(service).listMine(19L, 0, 10);
    }
    @Test void adminCanCreateAndInspect() throws Exception {
        when(service.listMine(19L, 1, 5)).thenReturn(ResultPageDTO.of(List.of(), 1, 5, 1));
        asRole(post(URL).contentType(MediaType.APPLICATION_JSON).content(FORM), "ADMIN").andExpect(status().isCreated());
        asRole(get(URL + "/mine").param("propertyId", "19").param("page", "1").param("size", "5"), "ADMIN")
                .andExpect(status().isOk()); verify(service).listMine(19L, 1, 5);
    }
    @Test void mineIsNotAccidentallyPublic() throws Exception {
        mvc.perform(get(URL + "/mine").param("propertyId", "19")).andExpect(status().isUnauthorized());
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(FORM)).andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }
    @Test void guestCannotReadMineOrCreate() throws Exception {
        asRole(get(URL + "/mine").param("propertyId", "19"), "GUEST").andExpect(status().isForbidden());
        asRole(post(URL).contentType(MediaType.APPLICATION_JSON).content(FORM), "GUEST").andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }
    @Test void missingPropertyFilterIs400() throws Exception {
        asRole(get(URL + "/mine"), "PARTNER").andExpect(status().isBadRequest()); verifyNoInteractions(service);
    }
    @Test void malformedFilterTypesAre400() throws Exception {
        asRole(get(URL + "/mine").param("propertyId", "abc"), "PARTNER").andExpect(status().isBadRequest());
        asRole(get(URL + "/mine").param("propertyId", "19").param("page", "x"), "PARTNER")
                .andExpect(status().isBadRequest()); verifyNoInteractions(service);
    }
    @Test void malformedJsonOrMissingRequiredFieldsAre400() throws Exception {
        for (String invalid : List.of("{", "{}", FORM.replace("\"propertyId\":19,", ""), FORM.replace("\"maxAdults\":2,", ""))) {
            asRole(post(URL).contentType(MediaType.APPLICATION_JSON).content(invalid), "PARTNER").andExpect(status().isBadRequest());
        }
        verifyNoInteractions(service);
    }
    @Test void boundsAndEnumValidationHappenBeforeService() throws Exception {
        for (String invalid : List.of(FORM.replace("Double room", "x".repeat(151)), FORM.replace("Double room", " "),
                FORM.replace("\"maxAdults\":2", "\"maxAdults\":0"), FORM.replace("\"maxChildren\":0", "\"maxChildren\":-1"),
                FORM.replace("500000", "-1"), FORM.replace("500000", "100.5"), FORM.replace("500000", "1000000000000000"),
                FORM.replace("ACTIVE", "PENDING"), FORM.replace("\"propertyId\":19", "\"propertyId\":0"))) {
            asRole(post(URL).contentType(MediaType.APPLICATION_JSON).content(invalid), "PARTNER").andExpect(status().isBadRequest());
        }
        verifyNoInteractions(service);
    }
    @Test void missingOrOtherOwnerMapsTo404() throws Exception {
        when(service.create(any())).thenThrow(new ResourceNotFoundException("Không tìm thấy chỗ nghỉ"));
        asRole(post(URL).contentType(MediaType.APPLICATION_JSON).content(FORM), "PARTNER").andExpect(status().isNotFound());
    }
    @Test void currentActorDeniedByServiceMapsTo403() throws Exception {
        when(service.listMine(19L, 0, 10)).thenThrow(new org.springframework.security.access.AccessDeniedException("locked"));
        asRole(get(URL + "/mine").param("propertyId", "19"), "PARTNER").andExpect(status().isForbidden());
    }
    @Test void lockOrIntegrityConflictDoesNotLeakCause() throws Exception {
        when(service.create(any())).thenThrow(new ResourceConflictException("Hãy thử lại", new RuntimeException("secret SQL")));
        asRole(post(URL).contentType(MediaType.APPLICATION_JSON).content(FORM), "PARTNER").andExpect(status().isConflict())
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("secret SQL"))));
    }
    @Test void paginationServiceValidationMapsTo400() throws Exception {
        when(service.listMine(19L, -1, 10)).thenThrow(new InvalidRequestException("page phải >= 0"));
        asRole(get(URL + "/mine").param("propertyId", "19").param("page", "-1"), "PARTNER").andExpect(status().isBadRequest());
    }
}
