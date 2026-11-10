package vn.staynest.feature.partneraccount;

import vn.staynest.feature.partneraccount.admin.PartnerAccountAdminController;

import java.util.List;
import vn.staynest.dto.ResultPageDTO;
import vn.staynest.exception.ResourceConflictException;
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
import vn.staynest.exception.ResourceNotFoundException;
import vn.staynest.feature.partneraccount.dto.PartnerResponse;
import vn.staynest.feature.partneraccount.dto.UpdatePartnerRequest;
import vn.staynest.security.SecurityConfig;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(PartnerAccountAdminController.class)
@Import({ SecurityConfig.class, GlobalExceptionHandler.class, UploadProperties.class })
class PartnerManagementHttpTest {
    static final String URL = "/api/v1/admin/partners/1";
    static final String ACTIVE_JSON = "{\"status\":\"ACTIVE\"}";
    @Autowired
    MockMvc mockMvc;
    @MockitoBean
    PartnerService service;
    @MockitoBean
    JwtDecoder decoder;
    @MockitoBean
    AuthenticationManager authenticationManager;

    ResultActions asRole(MockHttpServletRequestBuilder request, String role) throws Exception {
        String token = "manage-" + role;
        when(decoder.decode(token)).thenReturn(Jwt.withTokenValue(token)
                .header("alg", "HS256").subject("admin@example.com")
                .claim("userId", 100L).claim("role", role).build());
        return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    PartnerResponse response(String status) {
        Instant now = Instant.parse("2026-10-17T00:00:00Z");
        return new PartnerResponse(1L, 2L, "StayNest", status, now, now);
    }

    MockHttpServletRequestBuilder patchBody(String body) {
        return patch(URL).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    @Test
    void detailAdminReturnsSafeData() throws Exception {
        when(service.getById(1L)).thenReturn(response("PENDING"));
        asRole(get(URL), "ADMIN").andExpect(status().isOk())
                .andExpect(jsonPath("$.statusCode").value(200))
                .andExpect(jsonPath("$.data.id").value(1))
                .andExpect(jsonPath("$.data.userId").value(2))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.data.accessToken").doesNotExist());
    }

    @Test
    void detailWithoutJwtIs401() throws Exception {
        mockMvc.perform(get(URL)).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.statusCode").value(401));
        verifyNoInteractions(service);
    }

    @Test
    void detailGuestIs403() throws Exception {
        asRole(get(URL), "GUEST").andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test
    void detailPartnerIs403() throws Exception {
        asRole(get(URL), "PARTNER").andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test
    void detailMissingIs404() throws Exception {
        when(service.getById(1L)).thenThrow(new ResourceNotFoundException("Không tìm thấy Partner"));
        asRole(get(URL), "ADMIN").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.statusCode").value(404));
    }

    @Test
    void detailStaleAdminIs403() throws Exception {
        when(service.getById(1L)).thenThrow(new AccessDeniedException("internal actor detail"));
        asRole(get(URL), "ADMIN").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập"));
    }

    @Test
    void patchAdminDeserializesEnumAndReturns200() throws Exception {
        var request = new UpdatePartnerRequest(null, Partner.PartnerStatus.ACTIVE);
        when(service.update(1L, request)).thenReturn(response("ACTIVE"));
        asRole(patchBody(ACTIVE_JSON), "ADMIN").andExpect(status().isOk())
                .andExpect(jsonPath("$.statusCode").value(200))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));
        verify(service).update(1L, request);
    }

    @Test
    void patchWithoutJwtIs401() throws Exception {
        mockMvc.perform(patchBody(ACTIVE_JSON)).andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    @Test
    void patchGuestIs403BeforeJsonValidation() throws Exception {
        asRole(patchBody("{"), "GUEST").andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test
    void patchUnknownEnumIs400BeforeService() throws Exception {
        asRole(patchBody("{\"status\":\"ACTIVEE\"}"), "ADMIN")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.statusCode").value(400));
        verifyNoInteractions(service);
    }

    @Test
    void patchOverlongNameIs400BeforeService() throws Exception {
        asRole(patchBody("{\"companyName\":\"" + "A".repeat(201) + "\"}"), "ADMIN")
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void patchEmptyObjectReachesBusinessValidationAndReturns400() throws Exception {
        when(service.update(1L, new UpdatePartnerRequest(null, null)))
                .thenThrow(new InvalidRequestException("Cần gửi companyName hoặc status"));
        asRole(patchBody("{}"), "ADMIN").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.statusCode").value(400));
    }

    @Test
    void patchMissingPartnerIs404() throws Exception {
        when(service.update(1L, new UpdatePartnerRequest(null, Partner.PartnerStatus.ACTIVE)))
                .thenThrow(new ResourceNotFoundException("Không tìm thấy Partner"));
        asRole(patchBody(ACTIVE_JSON), "ADMIN").andExpect(status().isNotFound());
    }

    @Test
    void patchStaleActorIs403() throws Exception {
        when(service.update(1L, new UpdatePartnerRequest(null, Partner.PartnerStatus.ACTIVE)))
                .thenThrow(new AccessDeniedException("internal actor detail"));
        asRole(patchBody(ACTIVE_JSON), "ADMIN").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập"));
    }

    @Test
    void listDefaultsHaveCorrectMetaAndContent() throws Exception {
        when(service.list(0, 10, "id,asc", null)).thenReturn(ResultPageDTO.of(List.of(response("ACTIVE")), 0, 10, 1));
        asRole(get("/api/v1/admin/partners"), "ADMIN").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.meta.page").value(0))
                .andExpect(jsonPath("$.data.meta.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].id").value(1));
        verify(service).list(0, 10, "id,asc", null);
    }

    @Test
    void invalidPageTypeIs400() throws Exception {
        asRole(get("/api/v1/admin/partners").param("page", "abc"), "ADMIN")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.statusCode").value(400));
        verifyNoInteractions(service);
    }

    @Test
    void invalidStatusFilterIs400() throws Exception {
        asRole(get("/api/v1/admin/partners").param("status", "ACTIVEE"), "ADMIN")
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void listGuestIs403() throws Exception {
        asRole(get("/api/v1/admin/partners"), "GUEST").andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test
    void deleteAdminReturns200AndNullData() throws Exception {
        asRole(delete(URL), "ADMIN").andExpect(status().isOk())
                .andExpect(jsonPath("$.statusCode").value(200))
                .andExpect(jsonPath("$.data").value(org.hamcrest.Matchers.nullValue()));
        verify(service).delete(1L);
    }

    @Test
    void deleteGuestIs403() throws Exception {
        asRole(delete(URL), "GUEST").andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test
    void deleteConflictHasSafe409Response() throws Exception {
        doThrow(new ResourceConflictException("Không thể xóa hồ sơ", new RuntimeException("SQL secret")))
                .when(service).delete(1L);
        asRole(delete(URL), "ADMIN").andExpect(status().isConflict())
                .andExpect(jsonPath("$.statusCode").value(409))
                .andExpect(jsonPath("$.message").value("Không thể xóa hồ sơ"));
    }
}
