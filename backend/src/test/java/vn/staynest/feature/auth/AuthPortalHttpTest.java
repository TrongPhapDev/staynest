package vn.staynest.feature.auth;

import jakarta.servlet.http.Cookie;
import java.util.*;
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
import vn.staynest.feature.auth.guest.GuestAuthController;
import vn.staynest.feature.auth.partner.PartnerAuthController;
import vn.staynest.feature.auth.admin.AdminAuthController;
import vn.staynest.feature.auth.dto.*;
import vn.staynest.security.SecurityConfig;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({GuestAuthController.class,PartnerAuthController.class,AdminAuthController.class})
@Import({SecurityConfig.class,GlobalExceptionHandler.class,AuthExceptionHandler.class,UploadProperties.class})
class AuthPortalHttpTest {
    @Autowired MockMvc mvc;
    @MockitoBean AuthService service;
    @MockitoBean JwtDecoder decoder;
    @MockitoBean AuthenticationManager authenticationManager;
    String path(AuthPortal portal) { return "/api/v1/auth/" + portal.name().toLowerCase(Locale.ROOT); }
    AuthUserResponse user(AuthPortal portal) { return new AuthUserResponse(7L,"Portal User","portal@example.test",portal.name(),null); }
    String bearer(AuthPortal portal) {
        when(decoder.decode(portal.name())).thenReturn(Jwt.withTokenValue(portal.name()).header("alg","HS256")
                .subject("portal@example.test").claim("role",portal.name()).build());
        return "Bearer " + portal.name();
    }
    @Test void eachLoginDelegatesToFixedPortalAndDoesNotCacheTokens() throws Exception {
        for(AuthPortal portal:AuthPortal.values()) {
            when(service.loginForPortal(any(),any(),eq(portal))).thenReturn(new LoginResponse("test-access",900,user(portal)));
            mvc.perform(post(path(portal)+"/login").header("Origin","http://127.0.0.1:13006")
                    .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"portal@example.test\",\"password\":\"TestPass123!\"}"))
                    .andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store"))
                    .andExpect(jsonPath("$.data.user.role").value(portal.name()));
            verify(service).loginForPortal(any(),any(),eq(portal));
        }
    }
    @Test void meAcceptsOnlyMatchingJwtRoleForAllNineCombinations() throws Exception {
        for(AuthPortal portal:AuthPortal.values()) {
            when(service.getMeForPortal(anyString(),eq(portal))).thenReturn(user(portal));
            for(AuthPortal token:AuthPortal.values()) {
                mvc.perform(get(path(portal)+"/me").header(HttpHeaders.AUTHORIZATION,bearer(token)))
                        .andExpect(status().is(portal==token?200:403));
            }
        }
    }
    @Test void missingBearerCannotReadMe() throws Exception {
        for(AuthPortal portal:AuthPortal.values()) mvc.perform(get(path(portal)+"/me")).andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }
    @Test void cookieSessionReadIsNoStoreAndDoesNotInvokeRefresh() throws Exception {
        for(AuthPortal portal:AuthPortal.values()) {
            when(service.sessionForPortal(any(),eq(portal))).thenReturn(user(portal));
            mvc.perform(get(path(portal)+"/session").cookie(new Cookie(portal.refreshCookie(),"raw")))
                    .andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store"))
                    .andExpect(jsonPath("$.data.role").value(portal.name()));
        }
        verify(service,never()).refreshForPortal(any(),any(),any());
    }
    @Test void allNewCookieMutationEndpointsRejectUntrustedAndMissingOrigin() throws Exception {
        for(AuthPortal portal:AuthPortal.values()) for(String action:List.of("login","refresh","logout")) {
            mvc.perform(post(path(portal)+"/"+action).cookie(new Cookie(portal.refreshCookie(),"raw"))
                    .header("Origin","https://untrusted.example")).andExpect(status().isForbidden());
            mvc.perform(post(path(portal)+"/"+action).cookie(new Cookie(portal.refreshCookie(),"raw")))
                    .andExpect(status().isForbidden());
        }
        verifyNoInteractions(service);
    }
    @Test void refreshAndLogoutReceiveTheirOwnPortalNotCallerProvidedRole() throws Exception {
        for(AuthPortal portal:AuthPortal.values()) {
            when(service.refreshForPortal(any(),any(),eq(portal))).thenReturn(new LoginResponse("test-access",900,user(portal)));
            mvc.perform(post(path(portal)+"/refresh").header("Origin","http://127.0.0.1:13006")
                    .cookie(new Cookie(portal.refreshCookie(),"raw")))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.data.user.role").value(portal.name()));
            mvc.perform(post(path(portal)+"/logout").header("Origin","http://127.0.0.1:13006")
                    .cookie(new Cookie(portal.refreshCookie(),"raw")))
                    .andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store"));
            verify(service).logoutForPortal(any(),any(),eq(portal));
        }
    }
    @Test void invalidLoginBodyIsRejectedBeforeCallingService() throws Exception {
        mvc.perform(post(path(AuthPortal.GUEST)+"/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"not-email\",\"password\":\"\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }
}
