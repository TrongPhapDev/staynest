package vn.staynest.feature.property;

import vn.staynest.feature.property.admin.PropertyAdminController;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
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
import vn.staynest.dto.ResultPageDTO;
import vn.staynest.exception.GlobalExceptionHandler;
import vn.staynest.exception.ResourceConflictException;
import vn.staynest.exception.ResourceNotFoundException;
import vn.staynest.feature.property.dto.PropertyAdminResponse;
import vn.staynest.feature.property.dto.PropertyResponse;
import vn.staynest.feature.property.dto.RejectPropertyRequest;
import vn.staynest.security.SecurityConfig;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(PropertyAdminController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class, UploadProperties.class})
class PropertyAdminHttpTest {
    static final String URL = "/api/v1/admin/properties";
    @Autowired MockMvc mvc;
    @MockitoBean PropertyAdminService service;
    @MockitoBean JwtDecoder decoder;
    @MockitoBean AuthenticationManager authenticationManager;

    ResultActions asRole(MockHttpServletRequestBuilder request, String role) throws Exception {
        String token = "moderation-" + role;
        when(decoder.decode(token)).thenReturn(Jwt.withTokenValue(token).header("alg", "HS256")
                .subject("admin@example.com").claim("role", role).build());
        if (role.equals("ADMIN")) request.with(r -> { r.setRequestURI(r.getRequestURI().replace("/api/v1/partner/properties", "/api/v1/admin/properties")); return r; });
        return mvc.perform(request.header("Authorization", "Bearer " + token));
    }

    PropertyAdminResponse response(String status, String note) {
        return new PropertyAdminResponse(new PropertyResponse(19L, 7L, "StayNest", "HOMESTAY", null,
                "Da Lat", "12 Example", null, null, null, status, null, null), note);
    }

    @Test void adminApproveReturns200AndSafeResponse() throws Exception {
        when(service.approve(19L)).thenReturn(response("ACTIVE", null));
        asRole(post(URL + "/19/approve"), "ADMIN").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.property.id").value(19))
                .andExpect(jsonPath("$.data.property.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.property.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.data.property.partner").doesNotExist());
        verify(service).approve(19L);
    }

    @Test void adminRejectDeserializesReason() throws Exception {
        when(service.reject(19L, new RejectPropertyRequest("Thiếu địa chỉ"))).thenReturn(response("REJECTED", "Thiếu địa chỉ"));
        asRole(post(URL + "/19/reject").contentType(MediaType.APPLICATION_JSON)
                .content("{\"reason\":\"Thiếu địa chỉ\"}"), "ADMIN").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.property.status").value("REJECTED"))
                .andExpect(jsonPath("$.data.moderationNote").value("Thiếu địa chỉ"));
    }

    @Test void adminListDefaultPageAndFiltersAreTyped() throws Exception {
        when(service.list(0, 10, Property.PropertyStatus.PENDING, 7L))
                .thenReturn(ResultPageDTO.of(List.of(response("PENDING", null)), 0, 10, 1));
        asRole(get(URL).param("status", "PENDING").param("partnerId", "7"), "ADMIN")
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.meta.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].property.id").value(19));
        verify(service).list(0, 10, Property.PropertyStatus.PENDING, 7L);
    }

    @Test void listWithoutFiltersPassesNull() throws Exception {
        when(service.list(0, 10, null, null)).thenReturn(ResultPageDTO.of(List.of(), 0, 10, 0));
        asRole(get(URL), "ADMIN").andExpect(status().isOk()).andExpect(jsonPath("$.data.content").isEmpty());
        verify(service).list(0, 10, null, null);
    }

    @Test void allRoutesDenyAnonymous() throws Exception {
        mvc.perform(get(URL)).andExpect(status().isUnauthorized());
        mvc.perform(post(URL + "/19/approve")).andExpect(status().isUnauthorized());
        mvc.perform(post(URL + "/19/reject")).andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    @Test void partnerAndGuestCannotModerateEvenWithMalformedBody() throws Exception {
        for (String role : List.of("PARTNER", "GUEST")) {
            asRole(get(URL), role).andExpect(status().isForbidden());
            asRole(post(URL + "/19/approve"), role).andExpect(status().isForbidden());
            asRole(post(URL + "/19/reject").contentType(MediaType.APPLICATION_JSON).content("{"), role)
                    .andExpect(status().isForbidden());
        }
        verifyNoInteractions(service);
    }

    @Test void missingOrBlankReasonIs400BeforeService() throws Exception {
        for (String body : List.of("{}", "{\"reason\":null}", "{\"reason\":\"   \"}")) {
            asRole(post(URL + "/19/reject").contentType(MediaType.APPLICATION_JSON).content(body), "ADMIN")
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(service);
    }

    @Test void overlongReasonIs400() throws Exception {
        asRole(post(URL + "/19/reject").contentType(MediaType.APPLICATION_JSON)
                .content("{\"reason\":\"" + "A".repeat(1001) + "\"}"), "ADMIN").andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test void malformedJsonIs400() throws Exception {
        asRole(post(URL + "/19/reject").contentType(MediaType.APPLICATION_JSON).content("{"), "ADMIN")
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test void rejectWithoutBodyIs400() throws Exception {
        asRole(post(URL + "/19/reject"), "ADMIN").andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test void wrongPathIdTypeIs400() throws Exception {
        asRole(post(URL + "/abc/approve"), "ADMIN").andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test void wrongStatusOrPageTypeIs400() throws Exception {
        asRole(get(URL).param("status", "ACTIVEE"), "ADMIN").andExpect(status().isBadRequest());
        asRole(get(URL).param("page", "abc"), "ADMIN").andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test void alreadyModeratedIs409() throws Exception {
        when(service.approve(19L)).thenThrow(new ResourceConflictException("Chỉ chỗ nghỉ PENDING mới được duyệt hoặc từ chối"));
        asRole(post(URL + "/19/approve"), "ADMIN").andExpect(status().isConflict())
                .andExpect(jsonPath("$.statusCode").value(409));
    }

    @Test void staleAdminDbStateIs403() throws Exception {
        when(service.approve(19L)).thenThrow(new AccessDeniedException("internal actor detail"));
        asRole(post(URL + "/19/approve"), "ADMIN").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập"));
    }

    @Test void unknownPropertyIs404() throws Exception {
        when(service.approve(999L)).thenThrow(new ResourceNotFoundException("Không tìm thấy chỗ nghỉ"));
        asRole(post(URL + "/999/approve"), "ADMIN").andExpect(status().isNotFound());
    }

    @Test void lockConflictDoesNotExposeSqlCause() throws Exception {
        when(service.approve(19L)).thenThrow(new ResourceConflictException("Chỗ nghỉ đang được xử lý, vui lòng thử lại",
                new RuntimeException("SQL password or statement")));
        asRole(post(URL + "/19/approve"), "ADMIN").andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Chỗ nghỉ đang được xử lý, vui lòng thử lại"));
    }
}
