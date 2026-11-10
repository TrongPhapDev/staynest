package vn.staynest.feature.partneraccount;

import vn.staynest.feature.partneraccount.admin.PartnerAccountAdminController;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import vn.staynest.config.UploadProperties;
import vn.staynest.exception.DuplicateResourceException;
import vn.staynest.exception.GlobalExceptionHandler;
import vn.staynest.exception.ResourceNotFoundException;
import vn.staynest.feature.partneraccount.dto.CreatePartnerRequest;
import vn.staynest.feature.partneraccount.dto.PartnerResponse;
import vn.staynest.security.SecurityConfig;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(PartnerAccountAdminController.class)
@Import({ SecurityConfig.class, GlobalExceptionHandler.class, UploadProperties.class })
class PartnerControllerHttpTest {
    static final String URL = "/api/v1/admin/partners";

    @Test
    void legacyPartnerRoute_doesNotReachAdminService() throws Exception {
        when(jwtDecoder.decode("admin-token")).thenReturn(jwt("admin-token", "ADMIN"));
        mockMvc.perform(post("/api/v1/partners")
                .header(HttpHeaders.AUTHORIZATION, "Bearer admin-token")
                .contentType(MediaType.APPLICATION_JSON).content(VALID_JSON))
                .andExpect(status().isForbidden());
        verifyNoInteractions(partnerService);
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"GUEST", "PARTNER"})
    void list_nonAdminCannotReadPartnerAccounts(String role) throws Exception {
        when(jwtDecoder.decode(role)).thenReturn(jwt(role, role));
        mockMvc.perform(get(URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + role))
                .andExpect(status().isForbidden());
        verifyNoInteractions(partnerService);
    }
    static final String VALID_JSON = """
            {"userId":2,"companyName":"StayNest"}
            """;
    @Autowired
    MockMvc mockMvc;
    @MockitoBean
    PartnerService partnerService;
    @MockitoBean
    JwtDecoder jwtDecoder;
    @MockitoBean
    AuthenticationManager authenticationManager;

    Jwt jwt(String token, String role) {
        return Jwt.withTokenValue(token).header("alg", "HS256")
                .subject("admin@example.com").claim("userId", 100L).claim("role", role).build();
    }

    ResultActions asRole(String role, String body) throws Exception {
        String token = "token-" + role;
        when(jwtDecoder.decode(token)).thenReturn(jwt(token, role));
        return mockMvc.perform(post(URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    void invalidRequest(String body) throws Exception {
        asRole("ADMIN", body).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.statusCode").value(400));
        verifyNoInteractions(partnerService);
    }

    @Test
    void create_admin_returns201AndSafeResponse() throws Exception {
        var now = Instant.parse("2026-10-16T00:00:00Z");
        when(partnerService.create(any(CreatePartnerRequest.class)))
                .thenReturn(new PartnerResponse(7L, 2L, "StayNest", "PENDING", now, now));
        asRole("ADMIN", VALID_JSON).andExpect(status().isCreated())
                .andExpect(jsonPath("$.statusCode").value(201))
                .andExpect(jsonPath("$.data.id").value(7))
                .andExpect(jsonPath("$.data.userId").value(2))
                .andExpect(jsonPath("$.data.companyName").value("StayNest"))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.data.accessToken").doesNotExist());
        verify(partnerService).create(new CreatePartnerRequest(2L, "StayNest"));
    }

    @Test
    void create_withoutToken_returns401BeforeService() throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(VALID_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.statusCode").value(401));
        verifyNoInteractions(partnerService);
    }

    @Test
    void create_invalidToken_returns401BeforeService() throws Exception {
        when(jwtDecoder.decode("invalid-token")).thenThrow(new BadJwtException("invalid"));
        mockMvc.perform(post(URL).header(HttpHeaders.AUTHORIZATION, "Bearer invalid-token")
                .contentType(MediaType.APPLICATION_JSON).content(VALID_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.statusCode").value(401));
        verifyNoInteractions(partnerService);
    }

    @Test
    void create_guestWithInvalidBody_returns403BeforeValidation() throws Exception {
        asRole("GUEST", "{}").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.statusCode").value(403));
        verifyNoInteractions(partnerService);
    }

    @Test
    void create_partner_returns403BeforeService() throws Exception {
        asRole("PARTNER", VALID_JSON).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.statusCode").value(403));
        verifyNoInteractions(partnerService);
    }

    @Test
    void create_missingUserId_returns400() throws Exception {
        invalidRequest("""
                {"companyName":"StayNest"}
                """);
    }

    @Test
    void create_zeroUserId_returns400() throws Exception {
        invalidRequest("""
                {"userId":0,"companyName":"StayNest"}
                """);
    }

    @Test
    void create_negativeUserId_returns400() throws Exception {
        invalidRequest("""
                {"userId":-1,"companyName":"StayNest"}
                """);
    }

    @Test
    void create_blankCompanyName_returns400() throws Exception {
        invalidRequest("""
                {"userId":2,"companyName":"  "}
                """);
    }

    @Test
    void create_overlongCompanyName_returns400() throws Exception {
        invalidRequest("{\"userId\":2,\"companyName\":\"" + "A".repeat(201) + "\"}");
    }

    @Test
    void create_malformedJson_returns400() throws Exception {
        invalidRequest("{");
    }

    @Test
    void create_wrongIdType_returns400() throws Exception {
        invalidRequest("""
                {"userId":"abc","companyName":"StayNest"}
                """);
    }

    @Test
    void create_missingTarget_returns404() throws Exception {
        when(partnerService.create(any(CreatePartnerRequest.class)))
                .thenThrow(new ResourceNotFoundException("Không tìm thấy user"));
        asRole("ADMIN", VALID_JSON).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.statusCode").value(404));
    }

    @Test
    void create_duplicatePartner_returns409() throws Exception {
        when(partnerService.create(any(CreatePartnerRequest.class)))
                .thenThrow(new DuplicateResourceException("User đã có hồ sơ Partner"));
        asRole("ADMIN", VALID_JSON).andExpect(status().isConflict())
                .andExpect(jsonPath("$.statusCode").value(409));
    }

    @Test
    void create_serviceDeniesCurrentActor_returns403Not500() throws Exception {
        when(partnerService.create(any(CreatePartnerRequest.class)))
                .thenThrow(new AccessDeniedException("internal detail"));
        asRole("ADMIN", VALID_JSON).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.statusCode").value(403))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập"));
    }

    @Test
    void create_preflightFromAllowedOrigin_doesNotRequireJwt() throws Exception {
        mockMvc.perform(options(URL).header(HttpHeaders.ORIGIN, "http://localhost:3000")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:3000"));
        verifyNoInteractions(partnerService);
    }
}
