package vn.staynest.feature.user;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.*;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.*;
import vn.staynest.config.UploadProperties;
import vn.staynest.dto.ResultPageDTO;
import vn.staynest.exception.*;
import vn.staynest.feature.user.dto.*;
import vn.staynest.feature.user.admin.UserAdminController;
import vn.staynest.security.SecurityConfig;
import java.util.List;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(UserAdminController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class, UploadProperties.class})
class UserAdminHttpTest {
    @Autowired MockMvc mvc;
    @MockitoBean UserAdminService service;
    @MockitoBean UserLifecycleService lifecycleService;
    @MockitoBean JwtDecoder decoder;
    @MockitoBean AuthenticationManager authenticationManager;

    String bearer(String role) {
        when(decoder.decode(role)).thenReturn(Jwt.withTokenValue(role).header("alg","HS256")
                .subject("admin@example.test").claim("userId",1L).claim("role",role).build());
        return "Bearer " + role;
    }

    @Test void anonymousCannotListUsers() throws Exception {
        mvc.perform(get("/api/v1/admin/users")).andExpect(status().isUnauthorized()); verifyNoInteractions(service);
    }

    @Test void guestAndPartnerCannotReadOrMutateUsers() throws Exception {
        for (String role : List.of("GUEST","PARTNER")) {
            String token=bearer(role);
            mvc.perform(get("/api/v1/admin/users").header(HttpHeaders.AUTHORIZATION,token)).andExpect(status().isForbidden());
            mvc.perform(get("/api/v1/admin/users/2").header(HttpHeaders.AUTHORIZATION,token)).andExpect(status().isForbidden());
            mvc.perform(patch("/api/v1/admin/users/2").header(HttpHeaders.AUTHORIZATION,token)
                    .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"LOCKED\"}"))
                    .andExpect(status().isForbidden());
        }
        verifyNoInteractions(service);
    }

    @Test void adminGetsBoundedSafeDto() throws Exception {
        var dto=new AdminUserResponse(2L,"guest@example.test","Guest",User.UserRole.GUEST,User.UserStatus.ACTIVE,null,null);
        when(service.list(0,10,User.UserRole.GUEST,User.UserStatus.ACTIVE))
                .thenReturn(ResultPageDTO.of(List.of(dto),0,10,1));
        mvc.perform(get("/api/v1/admin/users?role=GUEST&status=ACTIVE").header(HttpHeaders.AUTHORIZATION,bearer("ADMIN")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.meta.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.content[0].passwordHash").doesNotExist())
                .andExpect(jsonPath("$.data.content[0].refreshTokens").doesNotExist());
    }

    @Test void strictStatusPayloadRejectsNullUnknownAndRole() throws Exception {
        String token=bearer("ADMIN");
        for (String body:List.of("{}","{\"status\":null}","{\"status\":\"INVALID\"}",
                "{\"status\":\"LOCKED\",\"role\":\"ADMIN\"}","{\"status\":\"ACTIVE\",\"fullName\":\"changed\"}")) {
            mvc.perform(patch("/api/v1/admin/users/2").header(HttpHeaders.AUTHORIZATION,token)
                    .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isBadRequest());
        }
        verifyNoInteractions(service);
    }

    @Test void adminCanUpdateStatus() throws Exception {
        when(service.updateStatus(2L,new UpdateUserStatusRequest(User.UserStatus.LOCKED)))
                .thenReturn(new AdminUserResponse(2L,"guest@example.test","Guest",User.UserRole.GUEST,User.UserStatus.LOCKED,null,null));
        mvc.perform(patch("/api/v1/admin/users/2").header(HttpHeaders.AUTHORIZATION,bearer("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"LOCKED\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("LOCKED"))
                .andExpect(jsonPath("$.data.passwordHash").doesNotExist());
    }

    @Test void invalidFilterAndIdReturn400() throws Exception {
        String token=bearer("ADMIN");
        mvc.perform(get("/api/v1/admin/users?role=SUPERUSER").header(HttpHeaders.AUTHORIZATION,token))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/admin/users/not-a-number").header(HttpHeaders.AUTHORIZATION,token))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test void missingUserReturns404() throws Exception {
        when(service.detail(999L)).thenThrow(new ResourceNotFoundException("Không tìm thấy User"));
        mvc.perform(get("/api/v1/admin/users/999").header(HttpHeaders.AUTHORIZATION,bearer("ADMIN")))
                .andExpect(status().isNotFound());
    }
}
