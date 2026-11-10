package vn.staynest.feature.auth;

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
import vn.staynest.exception.GlobalExceptionHandler;
import vn.staynest.feature.auth.dto.*;
import vn.staynest.feature.auth.guest.GuestAuthController;
import vn.staynest.feature.auth.partner.PartnerAuthController;
import vn.staynest.feature.auth.admin.AdminAuthController;
import vn.staynest.security.SecurityConfig;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({GuestAuthController.class, PartnerAuthController.class, AdminAuthController.class})
@Import({SecurityConfig.class,GlobalExceptionHandler.class,UploadProperties.class})
class AuthCacheHeadersTest {
    @Autowired MockMvc mvc;
    @MockitoBean AuthService service;
    @MockitoBean JwtDecoder decoder;
    @MockitoBean AuthenticationManager manager;
    AuthUserResponse user(){return new AuthUserResponse(1L,"Test User","cache@example.test","GUEST",null);}

    @Test void registerResponseIsNotStored() throws Exception {
        when(service.register(any())).thenReturn(new RegisterResponse(1L,"Test User","cache@example.test","GUEST",null));
        mvc.perform(post("/api/v1/auth/guest/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"fullName\":\"Test User\",\"email\":\"cache@example.test\",\"password\":\"TestPass123!\"}"))
                .andExpect(status().isCreated()).andExpect(header().string(HttpHeaders.CACHE_CONTROL,"no-store"));
    }
    @Test void loginResponseIsNotStored() throws Exception {
        when(service.login(any(),any())).thenReturn(new LoginResponse("test-token",900,user()));
        mvc.perform(post("/api/v1/auth/guest/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"cache@example.test\",\"password\":\"TestPass123!\"}"))
                .andExpect(status().isOk()).andExpect(header().string(HttpHeaders.CACHE_CONTROL,"no-store"));
    }
    @Test void refreshResponseIsNotStored() throws Exception {
        when(service.refresh(any(),any())).thenReturn(new LoginResponse("test-token",900,user()));
        mvc.perform(post("/api/v1/auth/guest/refresh")).andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL,"no-store"));
    }
    @Test void logoutResponseIsNotStored() throws Exception {
        mvc.perform(post("/api/v1/auth/guest/logout")).andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL,"no-store"));
    }
    @Test void currentUserResponseIsNotStored() throws Exception {
        when(decoder.decode("test-token")).thenReturn(Jwt.withTokenValue("test-token").header("alg","HS256")
                .subject("cache@example.test").claim("role","GUEST").build());
        when(service.getMe("cache@example.test")).thenReturn(user());
        mvc.perform(get("/api/v1/auth/guest/me").header(HttpHeaders.AUTHORIZATION,"Bearer test-token"))
                .andExpect(status().isOk()).andExpect(header().string(HttpHeaders.CACHE_CONTROL,"no-store"));
    }
}
