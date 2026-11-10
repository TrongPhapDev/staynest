package vn.staynest.security;

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.*;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import vn.staynest.config.UploadProperties;
import vn.staynest.exception.GlobalExceptionHandler;
import vn.staynest.feature.catalog.MediaUploadService;
import vn.staynest.feature.promotion.*;
import vn.staynest.feature.promotion.guest.PromotionGuestController;
import vn.staynest.feature.promotion.admin.PromotionAdminController;
import vn.staynest.feature.user.*;

import vn.staynest.feature.user.web.UserAccountController;
import vn.staynest.feature.user.admin.*;

import java.util.List;

@WebMvcTest({PromotionGuestController.class, PromotionAdminController.class, UserAdminController.class, UserAccountController.class})
@Import({SecurityConfig.class, GlobalExceptionHandler.class, UploadProperties.class})
class BackendCompletionHttpTest {
    @Test
    void legacyAdminEndpointsAreClosedEvenForAdmin() throws Exception {
        mvc.perform(get("/api/v1/users").with(role("ADMIN")))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/v1/users/2").with(role("ADMIN")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/cancellation-policies").with(role("ADMIN"))
                        .contentType("application/json").content("{}"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(lifecycle);
    }
    @Autowired MockMvc mvc;
    @MockitoBean PromotionService promotions;
    @MockitoBean UserAdminService userAdminService;
    @MockitoBean UserLifecycleService lifecycle;
    @MockitoBean UserAvatarService avatars;
    @MockitoBean UserProfileService profile;
    @MockitoBean MediaUploadService uploads;
    @MockitoBean JwtDecoder decoder;
    @MockitoBean AuthenticationManager manager;

    org.springframework.test.web.servlet.request.RequestPostProcessor role(String role) {
        return authentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        "test@example.com",
                        "test",
                        List.of(new SimpleGrantedAuthority("ROLE_" + role))));
    }

    @Test
    void guestCannotManagePromotions() throws Exception {
        mvc.perform(get("/api/v1/admin/promotions").with(role("GUEST")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(promotions);
    }

    @Test
    void anonymousCannotQuoteOrChangeRole() throws Exception {
        mvc.perform(
                        post("/api/v1/guest/promotions/quote")
                                .contentType("application/json")
                                .content("{\"code\":\"SALE\",\"originalPrice\":100}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(
                        patch("/api/v1/admin/users/2/role")
                                .contentType("application/json")
                                .content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void guestCanQuoteWithoutReserving() throws Exception {
        mvc.perform(
                        post("/api/v1/guest/promotions/quote")
                                .with(role("GUEST"))
                                .contentType("application/json")
                                .content("{\"code\":\"SALE\",\"originalPrice\":100}"))
                .andExpect(status().isOk());
        verify(promotions).quote(any());
    }

    @Test
    void quoteRejectsClientCounter() throws Exception {
        mvc.perform(
                        post("/api/v1/guest/promotions/quote")
                                .with(role("GUEST"))
                                .contentType("application/json")
                                .content(
                                        "{\"code\":\"SALE\",\"originalPrice\":100,\"usedCount\":0}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(promotions);
    }

    @Test
    void guestCannotChangeRoleOrDeleteUser() throws Exception {
        mvc.perform(
                        patch("/api/v1/admin/users/2/role")
                                .with(role("GUEST"))
                                .contentType("application/json")
                                .content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/v1/admin/users/2").with(role("GUEST")))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminRoleChangeRejectsMassAssignment() throws Exception {
        mvc.perform(
                        patch("/api/v1/admin/users/2/role")
                                .with(role("ADMIN"))
                                .contentType("application/json")
                                .content("{\"role\":\"ADMIN\",\"email\":\"other@test.com\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(lifecycle);
    }

    @Test
    void guestCanClearOwnAvatar() throws Exception {
        mvc.perform(delete("/api/v1/guest/users/me/avatar").with(role("GUEST")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.timestamp").value(org.hamcrest.Matchers.endsWith("Z")));
        verify(avatars).attach(null);
    }

    @Test
    void negativeAvatarIdIsRejected() throws Exception {
        mvc.perform(
                        patch("/api/v1/guest/users/me/avatar")
                                .with(role("GUEST"))
                                .contentType("application/json")
                                .content("{\"assetId\":-1}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(avatars);
    }

    @Test
    void corsAllowsConfiguredCredentialOrigin() throws Exception {
        mvc.perform(
                        options("/api/v1/guest/promotions/quote")
                                .header("Origin", "http://localhost:3001")
                                .header("Access-Control-Request-Method", "POST")
                                .header("Access-Control-Request-Headers", "Content-Type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3001"))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
    }

    @Test
    void corsRejectsUnknownOrigin() throws Exception {
        mvc.perform(
                        options("/api/v1/guest/promotions/quote")
                                .header("Origin", "https://evil.test")
                                .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden());
    }
}
