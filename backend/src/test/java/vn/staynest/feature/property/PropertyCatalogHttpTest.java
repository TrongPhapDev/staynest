package vn.staynest.feature.property;

import vn.staynest.feature.property.admin.PropertyAdminController;
import vn.staynest.feature.property.catalog.PropertyPublicController;
import vn.staynest.feature.property.partner.PropertyPartnerController;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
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
import vn.staynest.exception.InvalidRequestException;
import vn.staynest.exception.ResourceNotFoundException;
import vn.staynest.feature.property.dto.PropertyPublicResponse;
import vn.staynest.feature.property.dto.PropertyResponse;
import vn.staynest.security.SecurityConfig;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({PropertyPublicController.class, PropertyPartnerController.class, PropertyAdminController.class})
@Import({SecurityConfig.class, GlobalExceptionHandler.class, UploadProperties.class})
class PropertyCatalogHttpTest {
    static final String URL = "/api/v1/public/properties";
    @Autowired MockMvc mvc;
    @MockitoBean PropertyLifecycleService lifecycleService;
    @MockitoBean PropertyCatalogService catalog;
    @MockitoBean PropertyService privateService;
    @MockitoBean PropertyAdminService admin;
    @MockitoBean JwtDecoder decoder;
    @MockitoBean AuthenticationManager authenticationManager;

    PropertyPublicResponse response() {
        return new PropertyPublicResponse(19L, "StayNest", "HOMESTAY", null, "Da Lat", "12 Example",
                null, null, "Public description");
    }

    ResultActions asRole(MockHttpServletRequestBuilder request, String role) throws Exception {
        String token = "catalog-" + role;
        when(decoder.decode(token)).thenReturn(Jwt.withTokenValue(token).header("alg", "HS256")
                .subject("actor@example.com").claim("role", role).build());
        return mvc.perform(request.header("Authorization", "Bearer " + token));
    }

    @Test void anonymousListReturns200WithDefaultPaginationAndPublicFields() throws Exception {
        when(catalog.list(0, 10)).thenReturn(ResultPageDTO.of(List.of(response()), 0, 10, 1));
        mvc.perform(get(URL)).andExpect(status().isOk()).andExpect(jsonPath("$.statusCode").value(200))
                .andExpect(jsonPath("$.data.content[0].id").value(19))
                .andExpect(jsonPath("$.data.meta.pageSize").value(10))
                .andExpect(jsonPath("$.data.content[0].partnerId").doesNotExist())
                .andExpect(jsonPath("$.data.content[0].status").doesNotExist())
                .andExpect(jsonPath("$.data.content[0].moderationNote").doesNotExist());
        verifyNoInteractions(privateService, admin, decoder);
    }

    @Test void anonymousDetailReturns200WithoutInternalFields() throws Exception {
        when(catalog.getById(19L)).thenReturn(response());
        mvc.perform(get(URL + "/19")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(19))
                .andExpect(jsonPath("$.data.partnerId").doesNotExist())
                .andExpect(jsonPath("$.data.status").doesNotExist())
                .andExpect(jsonPath("$.data.moderationNote").doesNotExist())
                .andExpect(jsonPath("$.data.createdAt").doesNotExist());
        verifyNoInteractions(privateService, admin, decoder);
    }

    @Test void authenticatedRolesCanReadSamePublicView() throws Exception {
        when(catalog.getById(19L)).thenReturn(response());
        for (String role : List.of("GUEST", "PARTNER", "ADMIN")) {
            asRole(get(URL + "/19"), role).andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.moderationNote").doesNotExist());
        }
        verifyNoInteractions(privateService, admin);
    }

    @Test void customPageAndSizeReachCatalogService() throws Exception {
        when(catalog.list(2, 5)).thenReturn(ResultPageDTO.of(List.of(), 2, 5, 3));
        mvc.perform(get(URL).param("page", "2").param("size", "5")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").isEmpty());
        verify(catalog).list(2, 5);
    }

    @Test void hiddenOrMissingDetailReturns404ForAnonymous() throws Exception {
        when(catalog.getById(19L)).thenThrow(new ResourceNotFoundException("Không tìm thấy chỗ nghỉ"));
        mvc.perform(get(URL + "/19")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Không tìm thấy chỗ nghỉ"));
    }

    @Test void invalidPageTypeIs400BeforeService() throws Exception {
        mvc.perform(get(URL).param("page", "abc")).andExpect(status().isBadRequest());
        verifyNoInteractions(catalog);
    }

    @Test void invalidSizeRangeIs400() throws Exception {
        when(catalog.list(0, 51)).thenThrow(new InvalidRequestException("page phải >= 0; size từ 1 đến 50"));
        mvc.perform(get(URL).param("size", "51")).andExpect(status().isBadRequest());
    }

    @Test void zeroPropertyIdIs400() throws Exception {
        when(catalog.getById(0L)).thenThrow(new InvalidRequestException("id phải là số dương"));
        mvc.perform(get(URL + "/0")).andExpect(status().isBadRequest());
    }

    @Test void numericIdOverflowIs400BeforeService() throws Exception {
        mvc.perform(get(URL + "/9999999999999999999999999")).andExpect(status().isBadRequest());
        verifyNoInteractions(catalog);
    }

    @Test void privateMineAndAdminRemainProtectedForAnonymous() throws Exception {
        mvc.perform(get("/api/v1/partner/properties/mine")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/partner/properties/mine/19")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/admin/properties")).andExpect(status().isUnauthorized());
        verifyNoInteractions(catalog, privateService, admin);
    }

    @Test void guestStillCannotReachMineOrAdmin() throws Exception {
        asRole(get("/api/v1/partner/properties/mine"), "GUEST").andExpect(status().isForbidden());
        asRole(get("/api/v1/partner/properties/mine/19"), "GUEST").andExpect(status().isForbidden());
        asRole(get("/api/v1/admin/properties"), "GUEST").andExpect(status().isForbidden());
        verifyNoInteractions(catalog, privateService, admin);
    }

    @Test void partnerMineRouteStillUsesPrivateControllerAndDto() throws Exception {
        PropertyResponse privateDto = new PropertyResponse(19L, 7L, "StayNest", "HOMESTAY", null,
                "Da Lat", "12 Example", null, null, null, "PENDING", null, null);
        when(privateService.getMineById(19L)).thenReturn(privateDto);
        asRole(get("/api/v1/partner/properties/mine/19"), "PARTNER").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.partnerId").value(7))
                .andExpect(jsonPath("$.data.status").value("PENDING"));
        verifyNoInteractions(catalog, admin);
    }

    @Test void publicGetDoesNotMakePropertyPostPublic() throws Exception {
        mvc.perform(post("/api/v1/partner/properties")).andExpect(status().isUnauthorized());
        asRole(post("/api/v1/partner/properties"), "GUEST").andExpect(status().isForbidden());
        verifyNoInteractions(catalog, privateService, admin);
    }
}
