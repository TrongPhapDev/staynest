package vn.staynest.feature.property;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import vn.staynest.config.UploadProperties;
import vn.staynest.exception.GlobalExceptionHandler;
import vn.staynest.feature.property.catalog.PropertyPublicController;
import vn.staynest.feature.property.partner.PropertyPartnerController;
import vn.staynest.security.SecurityConfig;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({PropertyPartnerController.class, PropertyPublicController.class})
@Import({SecurityConfig.class, GlobalExceptionHandler.class, UploadProperties.class})
class PropertyRoleBoundaryHttpTest {
    @Autowired MockMvc mvc;
    @MockitoBean PropertyService service;
    @MockitoBean PropertyLifecycleService lifecycle;
    @MockitoBean PropertyCatalogService catalog;
    @MockitoBean JwtDecoder decoder;
    @MockitoBean AuthenticationManager manager;

    String bearer(String role) {
        when(decoder.decode(role)).thenReturn(Jwt.withTokenValue(role).header("alg", "HS256")
                .subject("actor@example.test").claim("role", role).build());
        return "Bearer " + role;
    }

    @ParameterizedTest
    @ValueSource(strings = {"GUEST", "PARTNER", "ADMIN"})
    void wrongPortalIsRejectedBeforeEveryManagementAction(String role) throws Exception {
        String auth = bearer(role);
        for (String portal : new String[]{"partner", "admin"}) {
            if (portal.equalsIgnoreCase(role)) continue;
            String base = "/api/v1/" + portal + "/properties";
            mvc.perform(get(base + "/mine").header("Authorization", auth)).andExpect(status().isForbidden());
            mvc.perform(get(base + "/mine/19").header("Authorization", auth)).andExpect(status().isForbidden());
            mvc.perform(post(base).header("Authorization", auth).contentType("application/json").content("{"))
                    .andExpect(status().isForbidden());
            mvc.perform(patch(base + "/19").header("Authorization", auth).contentType("application/json").content("{"))
                    .andExpect(status().isForbidden());
            for (String action : new String[]{"submit", "deactivate"}) {
                mvc.perform(post(base + "/19/" + action).header("Authorization", auth)).andExpect(status().isForbidden());
            }
            mvc.perform(delete(base + "/19").header("Authorization", auth)).andExpect(status().isForbidden());
        }
        verifyNoInteractions(service, lifecycle, catalog);
    }

    @ParameterizedTest
    @ValueSource(strings = {"GUEST", "PARTNER", "ADMIN"})
    void legacyCorePathsCannotReachEitherCatalogOrManagement(String role) throws Exception {
        String auth = bearer(role);
        for (String path : new String[]{"", "/19", "/mine", "/mine/19"}) {
            mvc.perform(get("/api/v1/properties" + path).header("Authorization", auth))
                    .andExpect(status().isForbidden());
        }
        verifyNoInteractions(service, lifecycle, catalog);
    }
}
