package vn.staynest.feature.auth;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import vn.staynest.config.UploadProperties;
import vn.staynest.exception.*;
import vn.staynest.feature.auth.dto.*;
import vn.staynest.feature.auth.guest.GuestAuthController;
import vn.staynest.feature.auth.partner.PartnerAuthController;
import vn.staynest.feature.auth.admin.AdminAuthController;
import vn.staynest.security.SecurityConfig;
import java.util.List;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({GuestAuthController.class, PartnerAuthController.class, AdminAuthController.class})
@Import({SecurityConfig.class,GlobalExceptionHandler.class,UploadProperties.class})
class AuthCredentialsHttpTest {
    static final String REGISTER="{\"fullName\":\"  New Guest  \" ,\"email\":\"  NEW@Example.Test  \" ,\"password\":\"TestPass123!\"}";
    @Autowired MockMvc mvc;
    @MockitoBean AuthService service;
    @MockitoBean JwtDecoder decoder;
    @MockitoBean AuthenticationManager manager;

    @Test void publicRegisterReturns201SafeDtoAndCanonicalInput() throws Exception {
        when(service.register(new RegisterRequest("New Guest","new@example.test","TestPass123!")))
                .thenReturn(new RegisterResponse(7L,"New Guest","new@example.test","GUEST",null));
        mvc.perform(post("/api/v1/auth/guest/register").contentType(MediaType.APPLICATION_JSON).content(REGISTER))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.data.role").value("GUEST"))
                .andExpect(jsonPath("$.data.email").value("new@example.test"))
                .andExpect(jsonPath("$.data.passwordHash").doesNotExist()).andExpect(jsonPath("$.data.password").doesNotExist())
                .andExpect(jsonPath("$.data.refreshToken").doesNotExist()).andExpect(jsonPath("$.data.accessToken").doesNotExist());
    }

    @Test void invalidRegisterFieldsAreRejectedBeforeService() throws Exception {
        for(String body:List.of("{}",REGISTER.replace("New Guest","A"),REGISTER.replace("New Guest","x".repeat(151)),
                REGISTER.replace("NEW@Example.Test","bad"),REGISTER.replace("TestPass123!","short"),
                REGISTER.replace("TestPass123!","é".repeat(37)),REGISTER.replace("TestPass123!"," ".repeat(8)))) {
            mvc.perform(post("/api/v1/auth/guest/register").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(service);
    }

    @Test void registerCannotRequestRoleStatusIdOrHash() throws Exception {
        for(String extra:List.of("\"role\":\"ADMIN\"","\"status\":\"ACTIVE\"","\"id\":9","\"passwordHash\":\"fake\"")) {
            mvc.perform(post("/api/v1/auth/guest/register").contentType(MediaType.APPLICATION_JSON)
                    .content(REGISTER.substring(0,REGISTER.length()-1)+","+extra+"}"))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(service);
    }

    @Test void duplicateRegisterReturns409() throws Exception {
        when(service.register(any())).thenThrow(new DuplicateResourceException("Email đã được sử dụng"));
        mvc.perform(post("/api/v1/auth/guest/register").contentType(MediaType.APPLICATION_JSON).content(REGISTER))
                .andExpect(status().isConflict());
    }

    @Test void loginNormalizesEmailAndPreservesPassword() throws Exception {
        when(service.loginForPortal(eq(new LoginRequest("new@example.test"," TestPass123! ")),any(), eq(vn.staynest.feature.auth.AuthPortal.GUEST)))
                .thenReturn(new LoginResponse("test-token",900,new AuthUserResponse(7L,"New Guest","new@example.test","GUEST",null)));
        mvc.perform(post("/api/v1/auth/guest/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"  NEW@Example.Test  \" ,\"password\":\" TestPass123! \"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.user.email").value("new@example.test"))
                .andExpect(jsonPath("$.data.refreshToken").doesNotExist());
    }

    @Test void loginRejectsOverlongUtf8PasswordAndUnknownFields() throws Exception {
        for(String body:List.of("{\"email\":\"a@b.test\",\"password\":\""+"é".repeat(37)+"\"}",
                "{\"email\":\"a@b.test\",\"password\":\"TestPass123!\",\"role\":\"ADMIN\"}",
                "{\"email\":\""+"a".repeat(256)+"@b.test\",\"password\":\"TestPass123!\"}")) {
            mvc.perform(post("/api/v1/auth/guest/login").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(service);
    }

    @Test void shortLegacyLoginIsCredential401NotValidation400() throws Exception {
        when(service.loginForPortal(any(),any(), eq(vn.staynest.feature.auth.AuthPortal.GUEST))).thenThrow(new org.springframework.security.authentication.BadCredentialsException("wrong"));
        mvc.perform(post("/api/v1/auth/guest/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"a@b.test\",\"password\":\"abc\"}"))
                .andExpect(status().isUnauthorized());
    }
}
