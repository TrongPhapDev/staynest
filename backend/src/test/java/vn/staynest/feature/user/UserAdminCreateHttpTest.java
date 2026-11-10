package vn.staynest.feature.user;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.*;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import vn.staynest.config.UploadProperties;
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
@Import({SecurityConfig.class,GlobalExceptionHandler.class,UploadProperties.class})
class UserAdminCreateHttpTest {
    static final String BODY="{\"email\":\"  NEW@Example.Test  \" ,\"fullName\":\"  New User  \" ,\"password\":\"TestPass123!\"}";
    @Autowired MockMvc mvc;
    @MockitoBean UserAdminService service;
    @MockitoBean UserLifecycleService lifecycleService;
    @MockitoBean JwtDecoder decoder;
    @MockitoBean AuthenticationManager authenticationManager;
    String bearer(String role){when(decoder.decode(role)).thenReturn(Jwt.withTokenValue(role).header("alg","HS256")
        .subject("admin@example.test").claim("userId",1L).claim("role",role).build());return "Bearer "+role;}

    @Test void adminGets201SafeDtoWithNormalizedRequest() throws Exception {
        when(service.create(new CreateUserRequest("new@example.test","New User","TestPass123!",null)))
            .thenReturn(new AdminUserResponse(7L,"new@example.test","New User",User.UserRole.GUEST,User.UserStatus.ACTIVE,null,null));
        mvc.perform(post("/api/v1/admin/users").header(HttpHeaders.AUTHORIZATION,bearer("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON).content(BODY)).andExpect(status().isCreated())
            .andExpect(jsonPath("$.statusCode").value(201)).andExpect(jsonPath("$.data.id").value(7))
            .andExpect(jsonPath("$.data.email").value("new@example.test"))
            .andExpect(jsonPath("$.data.passwordHash").doesNotExist()).andExpect(jsonPath("$.data.password").doesNotExist())
            .andExpect(jsonPath("$.data.refreshToken").doesNotExist()).andExpect(jsonPath("$.data.accessToken").doesNotExist());
    }

    @Test void anonymousAndNonAdminsCannotCreate() throws Exception {
        mvc.perform(post("/api/v1/admin/users").contentType(MediaType.APPLICATION_JSON).content(BODY))
            .andExpect(status().isUnauthorized());
        for(String role:List.of("GUEST","PARTNER")) {
            mvc.perform(post("/api/v1/admin/users").header(HttpHeaders.AUTHORIZATION,bearer(role))
                    .contentType(MediaType.APPLICATION_JSON).content(BODY)).andExpect(status().isForbidden());
        }
        verifyNoInteractions(service);
    }

    @Test void invalidEmailNameAndUtf8PasswordAre400() throws Exception {
        String token=bearer("ADMIN");
        for(String body:List.of(BODY.replace("NEW@Example.Test","invalid"),BODY.replace("New User","A"),
                BODY.replace("TestPass123!","short"),BODY.replace("TestPass123!","é".repeat(37)),
                BODY.replace("TestPass123!"," ".repeat(9)),BODY.replace("New User","x".repeat(151)))) {
            mvc.perform(post("/api/v1/admin/users").header(HttpHeaders.AUTHORIZATION,token)
                    .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isBadRequest());
        }
        verifyNoInteractions(service);
    }

    @Test void rejectsUnknownFieldsRatherThanTrustingClientStatus() throws Exception {
        String token=bearer("ADMIN");
        for(String field:List.of("\"status\":\"LOCKED\"","\"id\":99","\"passwordHash\":\"fake\"")) {
            mvc.perform(post("/api/v1/admin/users").header(HttpHeaders.AUTHORIZATION,token)
                    .contentType(MediaType.APPLICATION_JSON).content(BODY.substring(0,BODY.length()-1)+","+field+"}"))
                .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(service);
    }

    @Test void nullAndMissingPasswordAre400() throws Exception {
        String token=bearer("ADMIN");
        for(String body:List.of("{}","{\"email\":\"a@b.test\",\"fullName\":\"New User\",\"password\":null}")) {
            mvc.perform(post("/api/v1/admin/users").header(HttpHeaders.AUTHORIZATION,token)
                    .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isBadRequest());
        }
        verifyNoInteractions(service);
    }

    @Test void duplicateEmailMaps409() throws Exception {
        when(service.create(any())).thenThrow(new DuplicateResourceException("Email đã được sử dụng"));
        mvc.perform(post("/api/v1/admin/users").header(HttpHeaders.AUTHORIZATION,bearer("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON).content(BODY)).andExpect(status().isConflict());
    }

    @Test void staleOrLockedAdminMaps403() throws Exception {
        when(service.create(any())).thenThrow(new org.springframework.security.access.AccessDeniedException("stale"));
        mvc.perform(post("/api/v1/admin/users").header(HttpHeaders.AUTHORIZATION,bearer("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON).content(BODY)).andExpect(status().isForbidden());
    }
}
