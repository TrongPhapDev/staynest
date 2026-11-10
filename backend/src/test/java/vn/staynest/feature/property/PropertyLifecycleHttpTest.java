package vn.staynest.feature.property;

import vn.staynest.feature.property.partner.PropertyPartnerController;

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
import vn.staynest.feature.property.dto.*;
import vn.staynest.security.SecurityConfig;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(PropertyPartnerController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class, UploadProperties.class})
class PropertyLifecycleHttpTest {
    static final String URL = "/api/v1/partner/properties/19";
    static final String FORM = """
        {"name":"StayNest","propertyType":"HOMESTAY","city":"Da Lat","address":"12 Example",
         "starRating":null,"latitude":null,"longitude":null,"description":null}
        """;
    @Autowired MockMvc mvc;
    @MockitoBean PropertyService propertyService;
    @MockitoBean PropertyLifecycleService service;
    @MockitoBean JwtDecoder decoder;
    @MockitoBean AuthenticationManager authenticationManager;

    ResultActions asRole(MockHttpServletRequestBuilder request, String role) throws Exception {
        String token = "lifecycle-" + role;
        when(decoder.decode(token)).thenReturn(Jwt.withTokenValue(token).header("alg", "HS256")
                .subject("partner@example.com").claim("role", role).build());
        if (role.equals("ADMIN")) request.with(r -> { r.setRequestURI(r.getRequestURI().replace("/api/v1/partner/properties", "/api/v1/admin/properties")); return r; });
        return mvc.perform(request.header("Authorization", "Bearer " + token));
    }

    PropertyResponse response(String status) {
        return new PropertyResponse(19L, 7L, "StayNest", "HOMESTAY", null,
                "Da Lat", "12 Example", null, null, null, status, null, null);
    }

    @Test void ownerPatchParsesFormAndReturnsSafeDto() throws Exception {
        var expected = new UpdatePropertyRequest("StayNest", Property.PropertyType.HOMESTAY,
                null, "Da Lat", "12 Example", null, null, null);
        when(service.update(19L, expected)).thenReturn(response("PENDING"));
        asRole(patch(URL).contentType(MediaType.APPLICATION_JSON).content(FORM), "PARTNER")
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.partner").doesNotExist())
                .andExpect(jsonPath("$.data.everPublished").doesNotExist())
                .andExpect(jsonPath("$.data.moderationNote").doesNotExist());
        verify(service).update(19L, expected);
    }

    @Test void submitAndDeactivateUseDedicatedActions() throws Exception {
        when(service.submit(19L)).thenReturn(response("PENDING"));
        when(service.deactivate(19L)).thenReturn(response("INACTIVE"));
        asRole(post(URL + "/submit"), "PARTNER").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"));
        asRole(post(URL + "/deactivate"), "PARTNER").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("INACTIVE"));
    }

    @Test void deleteReturns200WithNullData() throws Exception {
        asRole(delete(URL), "PARTNER").andExpect(status().isOk()).andExpect(jsonPath("$.data").isEmpty());
        verify(service).delete(19L);
    }

    @Test void adminCanReachAllLifecycleRoutes() throws Exception {
        asRole(patch(URL).contentType(MediaType.APPLICATION_JSON).content(FORM), "ADMIN").andExpect(status().isOk());
        asRole(post(URL + "/submit"), "ADMIN").andExpect(status().isOk());
        asRole(post(URL + "/deactivate"), "ADMIN").andExpect(status().isOk());
        asRole(delete(URL), "ADMIN").andExpect(status().isOk());
        verify(service).delete(19L);
    }

    List<MockHttpServletRequestBuilder> routes() {
        return List.of(patch(URL).contentType(MediaType.APPLICATION_JSON).content(FORM),
                post(URL + "/submit"), post(URL + "/deactivate"), delete(URL));
    }

    @Test void anonymousCannotReachAnyMutation() throws Exception {
        for (var route : routes()) { mvc.perform(route).andExpect(status().isUnauthorized()); }
        verifyNoInteractions(service);
    }

    @Test void guestCannotReachAnyMutation() throws Exception {
        for (var route : routes()) { asRole(route, "GUEST").andExpect(status().isForbidden()); }
        verifyNoInteractions(service);
    }

    @Test void malformedJsonIs400() throws Exception {
        asRole(patch(URL).contentType(MediaType.APPLICATION_JSON).content("{"), "PARTNER")
                .andExpect(status().isBadRequest()); verifyNoInteractions(service);
    }

    @Test void missingRequiredContentIs400BeforeService() throws Exception {
        asRole(patch(URL).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Only name\"}"), "PARTNER")
                .andExpect(status().isBadRequest()); verifyNoInteractions(service);
    }

    @Test void invalidFieldBoundsAreRejected() throws Exception {
        for (String invalid : List.of(FORM.replace("StayNest", " "), FORM.replace("HOMESTAY", "INVALID"),
                FORM.replace("\"starRating\":null", "\"starRating\":6"),
                FORM.replace("\"latitude\":null", "\"latitude\":91"),
                FORM.replace("12 Example", "x".repeat(501)))) {
            asRole(patch(URL).contentType(MediaType.APPLICATION_JSON).content(invalid), "PARTNER")
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(service);
    }

    @Test void singleCoordinateIsRejected() throws Exception {
        asRole(patch(URL).contentType(MediaType.APPLICATION_JSON)
                .content(FORM.replace("\"latitude\":null", "\"latitude\":11")), "PARTNER")
                .andExpect(status().isBadRequest()); verifyNoInteractions(service);
    }

    @Test void wrongOwnerMapsTo404() throws Exception {
        when(service.submit(19L)).thenThrow(new ResourceNotFoundException("Không tìm thấy chỗ nghỉ"));
        asRole(post(URL + "/submit"), "PARTNER").andExpect(status().isNotFound());
    }

    @Test void repeatedActionMapsTo409() throws Exception {
        when(service.deactivate(19L)).thenThrow(new ResourceConflictException("Chỉ ACTIVE mới được ngừng hiển thị"));
        asRole(post(URL + "/deactivate"), "PARTNER").andExpect(status().isConflict());
    }

    @Test void fkConflictDoesNotExposeSqlCause() throws Exception {
        doThrow(new ResourceConflictException("Đang được tham chiếu", new RuntimeException("secret SQL")))
                .when(service).delete(19L);
        asRole(delete(URL), "PARTNER").andExpect(status().isConflict())
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("secret SQL"))));
    }

    @Test void invalidPathTypeIs400() throws Exception {
        asRole(post("/api/v1/partner/properties/no-number/submit"), "PARTNER").andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }
}
