package vn.staynest.feature.cancellationpolicy;

import vn.staynest.feature.cancellationpolicy.web.CancellationPolicyAdminController;
import vn.staynest.feature.cancellationpolicy.web.CancellationPolicyCatalogController;
import vn.staynest.feature.cancellationpolicy.web.CancellationPolicyController;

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
import vn.staynest.feature.cancellationpolicy.dto.*;
import vn.staynest.security.SecurityConfig;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({ CancellationPolicyController.class, CancellationPolicyAdminController.class,
        CancellationPolicyCatalogController.class })
@Import({ SecurityConfig.class, GlobalExceptionHandler.class, UploadProperties.class })
class CancellationPolicyHttpTest {
    static final String URL = "/api/v1/cancellation-policies", ADMIN = "/api/v1/admin/cancellation-policies";
    static final String FORM = """
            {"name":"Flexible","freeCancelBeforeHours":24,"penaltyPercent":50,"status":"ACTIVE"}
            """;
    @Autowired
    MockMvc mvc;
    @MockitoBean
    CancellationPolicyService service;
    @MockitoBean
    CancellationPolicyCatalogService catalog;
    @MockitoBean
    JwtDecoder decoder;
    @MockitoBean
    AuthenticationManager authenticationManager;

    ResultActions asRole(MockHttpServletRequestBuilder request, String role) throws Exception {
        String token = "policy-" + role;
        when(decoder.decode(token)).thenReturn(Jwt.withTokenValue(token).header("alg", "HS256")
                .subject("admin@example.com").claim("role", role).build());
        return mvc.perform(request.header("Authorization", "Bearer " + token));
    }

    CancellationPolicyPublicResponse publicPolicy() {
        return new CancellationPolicyPublicResponse(11L, "Flexible", 24, new BigDecimal("50.00"));
    }

    CancellationPolicyResponse adminPolicy() {
        return new CancellationPolicyResponse(11L, "Flexible", 24, new BigDecimal("50.00"), "ACTIVE", null, null);
    }

    @Test
    void publicListAnonymousUsesDefaultPageAndSafeDto() throws Exception {
        when(catalog.list(0, 10)).thenReturn(ResultPageDTO.of(List.of(publicPolicy()), 0, 10, 1));
        mvc.perform(get(URL)).andExpect(status().isOk()).andExpect(jsonPath("$.data.content[0].id").value(11))
                .andExpect(jsonPath("$.data.content[0].status").doesNotExist())
                .andExpect(jsonPath("$.data.content[0].createdAt").doesNotExist())
                .andExpect(jsonPath("$.data.meta.totalElements").value(1));
        verify(catalog).list(0, 10);
    }

    @Test
    void anonymousPublicDetailReturnsPolicy() throws Exception {
        when(catalog.getById(11L)).thenReturn(publicPolicy());
        mvc.perform(get(URL + "/11")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.freeCancelBeforeHours").value(24))
                .andExpect(jsonPath("$.data.penaltyPercent").value(50));
    }

    @Test
    void inactivePublicIs404EvenForAdmin() throws Exception {
        when(catalog.getById(11L)).thenThrow(new ResourceNotFoundException("Không tìm thấy chính sách hủy"));
        asRole(get(URL + "/11"), "ADMIN").andExpect(status().isNotFound());
        verifyNoInteractions(service);
    }

    @Test
    void adminCreateAndPatchDeserializeSeparateDtos() throws Exception {
        var create = new CreateCancellationPolicyRequest("Flexible", 24, new BigDecimal("50"),
                CancellationPolicy.PolicyStatus.ACTIVE);
        var update = new UpdateCancellationPolicyRequest("Flexible", 24, new BigDecimal("50"),
                CancellationPolicy.PolicyStatus.ACTIVE);
        when(service.create(create)).thenReturn(adminPolicy());
        when(service.update(11L, update)).thenReturn(adminPolicy());
        asRole(post(URL).contentType(MediaType.APPLICATION_JSON).content(FORM), "ADMIN").andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));
        asRole(patch(URL + "/11").contentType(MediaType.APPLICATION_JSON).content(FORM), "ADMIN")
                .andExpect(status().isOk());
        verify(service).create(create);
        verify(service).update(11L, update);
    }

    @Test
    void adminListIncludesInactiveAndAcceptsFilter() throws Exception {
        when(service.list(1, 5, CancellationPolicy.PolicyStatus.INACTIVE))
                .thenReturn(ResultPageDTO.of(List.of(), 1, 5, 1));
        asRole(get(ADMIN).param("page", "1").param("size", "5").param("status", "INACTIVE"), "ADMIN")
                .andExpect(status().isOk());
        verify(service).list(1, 5, CancellationPolicy.PolicyStatus.INACTIVE);
    }

    @Test
    void adminListDefaultsHaveNoStatusFilter() throws Exception {
        when(service.list(0, 10, null)).thenReturn(ResultPageDTO.of(List.of(adminPolicy()), 0, 10, 1));
        asRole(get(ADMIN), "ADMIN").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].status").value("ACTIVE"));
    }

    @Test
    void deleteReturns200AndNullData() throws Exception {
        asRole(delete(URL + "/11"), "ADMIN").andExpect(status().isOk()).andExpect(jsonPath("$.data").isEmpty());
        verify(service).delete(11L);
    }

    @Test
    void anonymousCannotMutateOrReadAdminList() throws Exception {
        mvc.perform(get(ADMIN)).andExpect(status().isUnauthorized());
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(FORM))
                .andExpect(status().isUnauthorized());
        mvc.perform(patch(URL + "/11").contentType(MediaType.APPLICATION_JSON).content(FORM))
                .andExpect(status().isUnauthorized());
        mvc.perform(delete(URL + "/11")).andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    @Test
    void partnerAndGuestAreForbiddenBeforeParsingPayload() throws Exception {
        for (String role : List.of("PARTNER", "GUEST")) {
            asRole(get(ADMIN), role).andExpect(status().isForbidden());
            asRole(post(URL).contentType(MediaType.APPLICATION_JSON).content("{"), role)
                    .andExpect(status().isForbidden());
            asRole(patch(URL + "/11").contentType(MediaType.APPLICATION_JSON).content("{"), role)
                    .andExpect(status().isForbidden());
            asRole(delete(URL + "/11"), role).andExpect(status().isForbidden());
        }
        verifyNoInteractions(service);
    }

    @Test
    void invalidFormsAre400BeforeService() throws Exception {
        for (String bad : List.of("{", "{}", FORM.replace("Flexible", " "), FORM.replace("Flexible", "x".repeat(151)),
                FORM.replace(":24", ":-1"), FORM.replace(":50", ":100.01"), FORM.replace(":50", ":-0.01"),
                FORM.replace(":50", ":12.345"), FORM.replace("ACTIVE", "PENDING"),
                FORM.replace("\"freeCancelBeforeHours\":24,", ""))) {
            asRole(post(URL).contentType(MediaType.APPLICATION_JSON).content(bad), "ADMIN")
                    .andExpect(status().isBadRequest());
            asRole(patch(URL + "/11").contentType(MediaType.APPLICATION_JSON).content(bad), "ADMIN")
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(service);
    }

    @Test
    void badQueryTypesAndOverflowAre400() throws Exception {
        mvc.perform(get(URL).param("page", "x")).andExpect(status().isBadRequest());
        mvc.perform(get(URL + "/999999999999999999999")).andExpect(status().isBadRequest());
        asRole(get(ADMIN).param("status", "PENDING"), "ADMIN").andExpect(status().isBadRequest());
    }

    @Test
    void serviceRejectsCurrentAdminDespiteOldJwt() throws Exception {
        when(service.list(0, 10, null))
                .thenThrow(new org.springframework.security.access.AccessDeniedException("locked"));
        asRole(get(ADMIN), "ADMIN").andExpect(status().isForbidden());
    }

    @Test
    void deleteFkConflictIs409WithoutCause() throws Exception {
        doThrow(new ResourceConflictException("Đang được tham chiếu", new RuntimeException("secret SQL"))).when(service)
                .delete(11L);
        asRole(delete(URL + "/11"), "ADMIN").andExpect(status().isConflict())
                .andExpect(content()
                        .string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("secret SQL"))));
    }

    @Test
    void missingPolicyAndInvalidIdMapCorrectly() throws Exception {
        doThrow(new ResourceNotFoundException("Không tìm thấy chính sách hủy")).when(service).delete(11L);
        asRole(delete(URL + "/11"), "ADMIN").andExpect(status().isNotFound());
        when(catalog.getById(0L)).thenThrow(new InvalidRequestException("id phải dương"));
        mvc.perform(get(URL + "/0")).andExpect(status().isBadRequest());
        asRole(delete(URL + "/abc"), "ADMIN").andExpect(status().isBadRequest());
    }
}
