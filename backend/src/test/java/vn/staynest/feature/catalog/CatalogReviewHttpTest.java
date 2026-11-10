package vn.staynest.feature.catalog;
import vn.staynest.feature.catalog.partner.CatalogContentPartnerController;
import vn.staynest.feature.catalog.catalog.CatalogContentPublicController;
import vn.staynest.feature.catalog.web.MediaController;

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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import vn.staynest.config.UploadProperties;
import vn.staynest.exception.*;
import vn.staynest.feature.review.*;
import vn.staynest.feature.review.guest.ReviewGuestController;
import vn.staynest.feature.review.web.ReviewReplyController;
import vn.staynest.feature.review.catalog.ReviewPublicController;
import vn.staynest.security.SecurityConfig;

import java.util.List;

@WebMvcTest({CatalogContentPartnerController.class, CatalogContentPublicController.class, MediaController.class, ReviewGuestController.class, ReviewReplyController.class, ReviewPublicController.class})
@Import({
    SecurityConfig.class,
    GlobalExceptionHandler.class,
    UploadProperties.class,
    CatalogExceptionHandler.class
})
class CatalogReviewHttpTest {
    @Autowired MockMvc mvc;
    @MockitoBean CatalogContentService content;
    @MockitoBean MediaUploadService upload;
    @MockitoBean MediaAssetRepository assets;
    @MockitoBean PropertyImageRepository images;
    @MockitoBean RoomImageRepository roomImages;
    @MockitoBean SiteMediaRepository site;
    @MockitoBean ObjectStorage storage;
    @MockitoBean ReviewService reviews;
    @MockitoBean JwtDecoder decoder;
    @MockitoBean AuthenticationManager manager;

    MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder request, String role) {
        return request.with(
                authentication(
                        UsernamePasswordAuthenticationToken.authenticated(
                                "fixture@example.test",
                                "test",
                                List.of(new SimpleGrantedAuthority("ROLE_" + role)))));
    }

    @Test
    void publicExperienceAndReviewsDoNotRequireLogin() throws Exception {
        mvc.perform(get("/api/v1/public/properties/1/experience")).andExpect(status().isOk());
        mvc.perform(get("/api/v1/public/reviews/property/1")).andExpect(status().isOk());
        verify(content).read(1L, false);
        verify(reviews).list(1L, 0, 5, null, "NEWEST");
    }

    @Test
    void ownerAndUploadRoutesRejectGuest() throws Exception {
        mvc.perform(get("/api/v1/partner/properties/mine/1/experience"))
                .andExpect(status().isUnauthorized());
        mvc.perform(as(get("/api/v1/partner/properties/mine/1/experience"), "GUEST"))
                .andExpect(status().isForbidden());
        mvc.perform(as(post("/api/v1/partner/media"), "GUEST")).andExpect(status().isForbidden());
        verifyNoInteractions(content, upload);
    }

    @Test
    void galleryPayloadRequiresListsAndNonblankCaptions() throws Exception {
        for (String body :
                List.of("{}", "{\"photos\":[{\"assetId\":1,\"caption\":\" \"}],\"amenities\":[]}"))
            mvc.perform(
                            as(put("/api/v1/partner/properties/1/experience"), "PARTNER")
                                    .contentType("application/json")
                                    .content(body))
                    .andExpect(status().isBadRequest());
        verifyNoInteractions(content);
    }

    @Test
    void validGalleryWriteReachesOwnershipService() throws Exception {
        mvc.perform(
                        as(put("/api/v1/partner/properties/1/experience"), "PARTNER")
                                .contentType("application/json")
                                .content("{\"photos\":[],\"amenities\":[]}"))
                .andExpect(status().isOk());
        verify(content).update(eq(1L), isNull(), any());
    }

    @Test
    void reviewInputRejectsMissingBookingAndOutOfRangeScore() throws Exception {
        for (String body :
                List.of(
                        "{\"rating\":5,\"comment\":\"Good\"}",
                        "{\"bookingId\":1,\"rating\":6,\"comment\":\"Good\"}"))
            mvc.perform(
                            as(post("/api/v1/guest/reviews"), "GUEST")
                                    .contentType("application/json")
                                    .content(body))
                    .andExpect(status().isBadRequest());
        verifyNoInteractions(reviews);
    }

    @Test
    void guestCannotReplyAndVersionIsRequired() throws Exception {
        mvc.perform(as(patch("/api/v1/partner/reviews/1/response"), "GUEST"))
                .andExpect(status().isForbidden());
        mvc.perform(
                        as(patch("/api/v1/partner/reviews/1/response"), "PARTNER")
                                .contentType("application/json")
                                .content("{\"response\":\"Thank you\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(reviews);
    }

    @Test
    void sharedReplyControllerStillEnforcesEachPortalRole() throws Exception {
        for (String role : java.util.List.of("ADMIN", "PARTNER")) {
            String ownPortal = role.toLowerCase(java.util.Locale.ROOT);
            String otherPortal = role.equals("ADMIN") ? "partner" : "admin";
            mvc.perform(as(patch("/api/v1/" + otherPortal + "/reviews/1/response"), role))
                    .andExpect(status().isForbidden());
            mvc.perform(as(patch("/api/v1/" + ownPortal + "/reviews/1/response"), role)
                            .contentType("application/json")
                            .content("{\"response\":\"Thank you\"}"))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(reviews);
    }

    @Test
    void binaryImageHasTypeAndNosniffAndUnknownImageIs404() throws Exception {
        var asset = mock(MediaAsset.class);
        when(content.visibleAsset(1L)).thenReturn(asset);
        when(content.visibleAsset(2L)).thenThrow(new ResourceNotFoundException("Missing"));
        when(asset.getContentType()).thenReturn("image/webp");
        when(asset.getObjectKey()).thenReturn("fixture");
        when(storage.get("fixture")).thenReturn(new byte[] {1, 2, 3});
        mvc.perform(get("/api/v1/media/1"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/webp"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(content().bytes(new byte[] {1, 2, 3}));
        mvc.perform(get("/api/v1/media/2")).andExpect(status().isNotFound());
    }
}
