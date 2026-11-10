package vn.staynest.feature.roomtype;

import vn.staynest.feature.roomtype.catalog.RoomTypePublicController;
import vn.staynest.feature.roomtype.partner.RoomTypePartnerController;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import vn.staynest.config.UploadProperties;
import vn.staynest.dto.ResultPageDTO;
import vn.staynest.exception.*;
import vn.staynest.feature.roomtype.dto.*;
import vn.staynest.security.SecurityConfig;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({RoomTypePartnerController.class, RoomTypePublicController.class})
@Import({SecurityConfig.class,GlobalExceptionHandler.class,UploadProperties.class})
class RoomTypeCatalogManagementHttpTest {
    static final String URL="/api/v1/public/room-types";
    static final String FORM="""
        {"name":"Double","description":null,"maxAdults":2,"maxChildren":0,"basePrice":500000,"status":"INACTIVE"}
        """;
    @Autowired MockMvc mvc;
    @MockitoBean RoomTypeService service;
    @MockitoBean RoomTypeCatalogService catalog;
    @MockitoBean JwtDecoder decoder;
    @MockitoBean AuthenticationManager authenticationManager;
    ResultActions asRole(MockHttpServletRequestBuilder request,String role)throws Exception {
        String token="room-manage-"+role;
        when(decoder.decode(token)).thenReturn(Jwt.withTokenValue(token).header("alg","HS256")
                .subject("owner@example.com").claim("role",role).build());
        if (role.equals("ADMIN")) request.with(r -> { r.setRequestURI(r.getRequestURI().replace("/api/v1/partner/", "/api/v1/admin/")); return r; });
        return mvc.perform(request.header("Authorization","Bearer "+token));
    }
    RoomTypePublicResponse publicRoom() { return new RoomTypePublicResponse(31L,19L,"Double",null,2,0,new BigDecimal("500000")); }
    @Test void anonymousCanListCatalogWithDefaultsAndSafeDto()throws Exception {
        when(catalog.list(19L,0,10)).thenReturn(ResultPageDTO.of(List.of(publicRoom()),0,10,1));
        mvc.perform(get(URL).param("propertyId","19")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].id").value(31))
                .andExpect(jsonPath("$.data.content[0].status").doesNotExist())
                .andExpect(jsonPath("$.data.content[0].createdAt").doesNotExist())
                .andExpect(jsonPath("$.data.content[0].property").doesNotExist())
                .andExpect(jsonPath("$.data.content[0].partnerId").doesNotExist())
                .andExpect(jsonPath("$.data.meta.totalElements").value(1));
    }
    @Test void anonymousCanReadNumericDetailWithBasePrice()throws Exception {
        when(catalog.getById(31L)).thenReturn(publicRoom());
        mvc.perform(get(URL+"/31")).andExpect(status().isOk()).andExpect(jsonPath("$.data.basePrice").value(500000));
    }
    @Test void listRequiresPropertyIdAndTypedPagination()throws Exception {
        mvc.perform(get(URL)).andExpect(status().isBadRequest());
        mvc.perform(get(URL).param("propertyId","x")).andExpect(status().isBadRequest());
        mvc.perform(get(URL).param("propertyId","19").param("page","x")).andExpect(status().isBadRequest());
        verifyNoInteractions(catalog);
    }
    @Test void listPassesTypedPageAndHiddenParent404()throws Exception {
        when(catalog.list(19L,1,5)).thenThrow(new ResourceNotFoundException("Không tìm thấy chỗ nghỉ"));
        mvc.perform(get(URL).param("propertyId","19").param("page","1").param("size","5"))
                .andExpect(status().isNotFound()); verify(catalog).list(19L,1,5);
    }
    @Test void hiddenRoomStays404EvenForAdmin()throws Exception {
        when(catalog.getById(31L)).thenThrow(new ResourceNotFoundException("Không tìm thấy loại phòng"));
        asRole(get(URL+"/31"),"ADMIN").andExpect(status().isNotFound()); verifyNoInteractions(service);
    }
    @Test void zeroAndOverflowIdsAre400()throws Exception {
        when(catalog.getById(0L)).thenThrow(new InvalidRequestException("id phải dương"));
        mvc.perform(get(URL+"/0")).andExpect(status().isBadRequest());
        mvc.perform(get(URL+"/999999999999999999999999")).andExpect(status().isBadRequest());
    }
    @Test void mineDoesNotMatchPublicDetailOrBecomePublic()throws Exception {
        mvc.perform(get("/api/v1/partner/room-types/mine").param("propertyId","19")).andExpect(status().isUnauthorized());
        asRole(get("/api/v1/partner/room-types/mine").param("propertyId","19"),"GUEST").andExpect(status().isForbidden());
        verifyNoInteractions(catalog,service);
    }
    @Test void ownerPatchDeserializesFullEditableForm()throws Exception {
        var expected=new UpdateRoomTypeRequest("Double",null,2,0,new BigDecimal("500000"),RoomType.RoomStatus.INACTIVE);
        when(service.update(31L,expected)).thenReturn(new RoomTypeResponse(31L,19L,"Double",null,2,0,
                new BigDecimal("500000"),"INACTIVE",null,null));
        asRole(patch("/api/v1/partner/room-types"+"/31").contentType(MediaType.APPLICATION_JSON).content(FORM),"PARTNER")
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("INACTIVE"));
        verify(service).update(31L,expected);
    }
    @Test void adminCanPatchAndDelete()throws Exception {
        asRole(patch("/api/v1/partner/room-types"+"/31").contentType(MediaType.APPLICATION_JSON).content(FORM),"ADMIN").andExpect(status().isOk());
        asRole(delete("/api/v1/partner/room-types"+"/31"),"ADMIN").andExpect(status().isOk()).andExpect(jsonPath("$.data").isEmpty());
        verify(service).delete(31L);
    }
    @Test void anonymousAndGuestCannotMutate()throws Exception {
        mvc.perform(patch("/api/v1/partner/room-types"+"/31").contentType(MediaType.APPLICATION_JSON).content(FORM)).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/v1/partner/room-types"+"/31")).andExpect(status().isUnauthorized());
        asRole(patch("/api/v1/partner/room-types"+"/31").contentType(MediaType.APPLICATION_JSON).content("{"),"GUEST").andExpect(status().isForbidden());
        asRole(delete("/api/v1/partner/room-types"+"/31"),"GUEST").andExpect(status().isForbidden()); verifyNoInteractions(service);
    }
    @Test void invalidFormsAre400BeforeService()throws Exception {
        for(String invalid:List.of("{","{}",FORM.replace("Double"," "),FORM.replace("500000","0.5"),
                FORM.replace("\"maxAdults\":2","\"maxAdults\":0"),FORM.replace("INACTIVE","PENDING"))) {
            asRole(patch("/api/v1/partner/room-types"+"/31").contentType(MediaType.APPLICATION_JSON).content(invalid),"PARTNER")
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(service);
    }
    @Test void missingOrOtherOwnerIs404()throws Exception {
        doThrow(new ResourceNotFoundException("Không tìm thấy loại phòng")).when(service).delete(31L);
        asRole(delete("/api/v1/partner/room-types"+"/31"),"PARTNER").andExpect(status().isNotFound());
    }
    @Test void referenceConflictIs409WithoutSqlCause()throws Exception {
        doThrow(new ResourceConflictException("Đang được tham chiếu",new RuntimeException("secret SQL"))).when(service).delete(31L);
        asRole(delete("/api/v1/partner/room-types"+"/31"),"PARTNER").andExpect(status().isConflict())
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("secret SQL"))));
    }
    @Test void malformedMutationIdIs400()throws Exception {
        asRole(delete("/api/v1/partner/room-types"+"/not-number"),"PARTNER").andExpect(status().isBadRequest()); verifyNoInteractions(service);
    }
}
