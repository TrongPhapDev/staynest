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
import vn.staynest.feature.auth.dto.AuthUserResponse;
import vn.staynest.feature.user.dto.UpdateProfileRequest;

import vn.staynest.feature.user.web.UserAccountController;
import vn.staynest.feature.user.admin.*;
import vn.staynest.security.SecurityConfig;
import java.util.List;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({UserAccountController.class, UserAdminController.class})
@Import({SecurityConfig.class,GlobalExceptionHandler.class,UploadProperties.class})
class UserProfileHttpTest {
    @Autowired MockMvc mvc;
    @MockitoBean UserProfileService profile;
    @MockitoBean UserAvatarService avatars;
    @MockitoBean vn.staynest.feature.catalog.MediaUploadService uploads;
    @MockitoBean UserAdminService admin;
    @MockitoBean UserLifecycleService lifecycleService;
    @MockitoBean JwtDecoder decoder;
    @MockitoBean AuthenticationManager authenticationManager;

    String bearer(String role) {
        when(decoder.decode(role)).thenReturn(Jwt.withTokenValue(role).header("alg","HS256")
                .subject("me@example.test").claim("userId",7L).claim("role",role).build());return "Bearer "+role;
    }

    @Test void guestPartnerAndAdminCanReachOwnProfileRoute() throws Exception {
        when(profile.update(any())).thenReturn(new AuthUserResponse(7L,"New Name","me@example.test","GUEST",null));
        for(String role:List.of("GUEST","PARTNER","ADMIN")) {
            mvc.perform(patch("/api/v1/"+role.toLowerCase()+"/users/me").header(HttpHeaders.AUTHORIZATION,bearer(role))
                    .contentType(MediaType.APPLICATION_JSON).content("{\"fullName\":\"New Name\"}"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.data.id").value(7))
                    .andExpect(jsonPath("$.data.fullName").value("New Name"))
                    .andExpect(jsonPath("$.data.passwordHash").doesNotExist())
                    .andExpect(jsonPath("$.data.refreshToken").doesNotExist());
        }
        verifyNoInteractions(admin);
    }

    @Test void anonymousCannotEditProfile() throws Exception {
        mvc.perform(patch("/api/v1/guest/users/me").contentType(MediaType.APPLICATION_JSON)
                .content("{\"fullName\":\"New Name\"}")).andExpect(status().isUnauthorized());
        verifyNoInteractions(profile,admin);
    }

    @Test void invalidTokenCannotEditProfile() throws Exception {
        when(decoder.decode("bad")).thenThrow(new BadJwtException("invalid"));
        mvc.perform(patch("/api/v1/guest/users/me").header(HttpHeaders.AUTHORIZATION,"Bearer bad")
                .contentType(MediaType.APPLICATION_JSON).content("{\"fullName\":\"New Name\"}"))
                .andExpect(status().isUnauthorized());verifyNoInteractions(profile);
    }

    @Test void unknownRoleIsRejectedBeforeService() throws Exception {
        mvc.perform(patch("/api/v1/guest/users/me").header(HttpHeaders.AUTHORIZATION,bearer("OTHER"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"fullName\":\"New Name\"}"))
                .andExpect(status().isForbidden());verifyNoInteractions(profile);
    }

    @Test void strictPayloadDoesNotAllowMassAssignmentOrAvatarYet() throws Exception {
        String token=bearer("GUEST");
        for(String extra:List.of("\"role\":\"ADMIN\"","\"status\":\"ACTIVE\"","\"userId\":99",
                "\"email\":\"other@example.test\"","\"password\":\"OtherPass123!\"","\"avatarFileKey\":\"other-key\"")) {
            mvc.perform(patch("/api/v1/guest/users/me").header(HttpHeaders.AUTHORIZATION,token)
                    .contentType(MediaType.APPLICATION_JSON).content("{\"fullName\":\"New Name\","+extra+"}"))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(profile,admin);
    }

    @Test void nullBlankLongAndMissingBodyAre400() throws Exception {
        String token=bearer("GUEST");
        for(String body:List.of("{}","{\"fullName\":null}","{\"fullName\":\"   \"}",
                "{\"fullName\":\""+"x".repeat(151)+"\"}")) {
            mvc.perform(patch("/api/v1/guest/users/me").header(HttpHeaders.AUTHORIZATION,token)
                    .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isBadRequest());
        }
        mvc.perform(patch("/api/v1/guest/users/me").header(HttpHeaders.AUTHORIZATION,token)
                .contentType(MediaType.APPLICATION_JSON)).andExpect(status().isBadRequest());
        verifyNoInteractions(profile);
    }

    @Test void guestStillCannotPatchAnotherUser() throws Exception {
        mvc.perform(patch("/api/v1/admin/users/99").header(HttpHeaders.AUTHORIZATION,bearer("GUEST"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"LOCKED\"}"))
                .andExpect(status().isForbidden());verifyNoInteractions(profile,admin);
    }

    @Test void lockedAccountIsDeniedByService() throws Exception {
        when(profile.update(any())).thenThrow(new org.springframework.security.access.AccessDeniedException("locked"));
        mvc.perform(patch("/api/v1/guest/users/me").header(HttpHeaders.AUTHORIZATION,bearer("GUEST"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"fullName\":\"New Name\"}"))
                .andExpect(status().isForbidden());
    }
}
