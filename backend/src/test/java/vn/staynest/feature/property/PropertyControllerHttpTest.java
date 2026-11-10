package vn.staynest.feature.property;

import vn.staynest.feature.property.partner.PropertyPartnerController;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import vn.staynest.config.UploadProperties;
import vn.staynest.exception.GlobalExceptionHandler;
import vn.staynest.exception.InvalidRequestException;
import vn.staynest.exception.ResourceConflictException;
import vn.staynest.exception.ResourceNotFoundException;
import vn.staynest.feature.property.dto.CreatePropertyRequest;
import vn.staynest.feature.property.dto.PropertyResponse;
import vn.staynest.security.SecurityConfig;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

                                                                                           
@WebMvcTest(PropertyPartnerController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class, UploadProperties.class})
class PropertyControllerHttpTest {
    static final String URL = "/api/v1/partner/properties";
    static final String BODY = """
        {"name":"StayNest","propertyType":"VILLA","city":"Da Lat","address":"12 Example"}
        """;
    @Autowired MockMvc mvc;
    @MockitoBean PropertyLifecycleService lifecycleService;
    @MockitoBean PropertyService service;
    @MockitoBean JwtDecoder decoder;
    @MockitoBean AuthenticationManager authenticationManager;

    MockHttpServletRequestBuilder body(String json) {
        return post(URL).contentType(MediaType.APPLICATION_JSON).content(json);
    }

    ResultActions asRole(MockHttpServletRequestBuilder request, String role) throws Exception {
        String token = "property-" + role;
        when(decoder.decode(token)).thenReturn(Jwt.withTokenValue(token).header("alg", "HS256")
            .subject("actor@example.com").claim("role", role).build());
        if (role.equals("ADMIN")) request.with(r -> { r.setRequestURI(r.getRequestURI().replace("/api/v1/partner/properties", "/api/v1/admin/properties")); return r; });
        return mvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    PropertyResponse response() {
        var now = Instant.parse("2026-10-25T00:00:00Z");
        return new PropertyResponse(19L, 7L, "StayNest", "VILLA", null, "Da Lat", "12 Example",
            null, null, null, "PENDING", now, now);
    }

    @Test void partnerPostReturnsReal201AndSafeJson() throws Exception {
        when(service.create(any())).thenReturn(response());
        asRole(body(BODY), "PARTNER").andExpect(status().isCreated())
            .andExpect(jsonPath("$.statusCode").value(201))
            .andExpect(jsonPath("$.data.id").value(19))
            .andExpect(jsonPath("$.data.partnerId").value(7))
            .andExpect(jsonPath("$.data.status").value("PENDING"))
            .andExpect(jsonPath("$.data.partner").doesNotExist())
            .andExpect(jsonPath("$.data.moderationNote").doesNotExist());
        verify(service).create(new CreatePropertyRequest(null, "StayNest", Property.PropertyType.VILLA,
            null, "Da Lat", "12 Example", null, null, null));
    }

    @Test void adminPostPassesPartnerIdToService() throws Exception {
        when(service.create(any())).thenReturn(response());
        asRole(body(BODY.replace("{", "{\"partnerId\":7,")), "ADMIN").andExpect(status().isCreated());
        verify(service).create(argThat(r -> Long.valueOf(7).equals(r.partnerId())));
    }

    @Test void anonymousPostIs401BeforeService() throws Exception {
        mvc.perform(body(BODY)).andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    @Test void guestIs403BeforeMalformedBody() throws Exception {
        asRole(body("{"), "GUEST").andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test void missingCityIs400() throws Exception {
        asRole(body(BODY.replace("\"city\":\"Da Lat\",", "")), "PARTNER").andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test void address500Accepted501Rejected() throws Exception {
        when(service.create(any())).thenReturn(response());
        asRole(body(BODY.replace("12 Example", "A".repeat(500))), "PARTNER").andExpect(status().isCreated());
        clearInvocations(service);
        asRole(body(BODY.replace("12 Example", "A".repeat(501))), "PARTNER").andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test void missingLongitudeIs400() throws Exception {
        asRole(body(BODY.replace("{", "{\"latitude\":11.94,")), "PARTNER").andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test void invalidEnumIs400() throws Exception {
        asRole(body(BODY.replace("VILLA", "VILA")), "PARTNER").andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test void malformedJsonIs400() throws Exception {
        asRole(body("{"), "PARTNER").andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test void zeroPartnerIdIs400BeforeService() throws Exception {
        asRole(body(BODY.replace("{", "{\"partnerId\":0,")), "ADMIN").andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test void serviceInvalidRequestIs400() throws Exception {
        when(service.create(any())).thenThrow(new InvalidRequestException("Admin cần gửi partnerId"));
        asRole(body(BODY), "ADMIN").andExpect(status().isBadRequest()).andExpect(jsonPath("$.statusCode").value(400));
    }

    @Test void serviceMissingOwnerIs404() throws Exception {
        when(service.create(any())).thenThrow(new ResourceNotFoundException("Không tìm thấy Partner"));
        asRole(body(BODY), "ADMIN").andExpect(status().isNotFound());
    }

    @Test void serviceStaleActorIs403() throws Exception {
        when(service.create(any())).thenThrow(new AccessDeniedException("internal detail"));
        asRole(body(BODY), "PARTNER").andExpect(status().isForbidden())
            .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập"));
    }

    @Test void serviceInvalidTargetIs409() throws Exception {
        when(service.create(any())).thenThrow(new ResourceConflictException("Partner chưa ACTIVE"));
        asRole(body(BODY), "ADMIN").andExpect(status().isConflict());
    }

}
