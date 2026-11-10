package vn.staynest.feature.property;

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
import vn.staynest.feature.property.dto.PropertyResponse;
import vn.staynest.security.SecurityConfig;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(PropertyPartnerController.class)
@Import({SecurityConfig.class,GlobalExceptionHandler.class,UploadProperties.class})
class PropertyMineHttpTest {
    static final String URL="/api/v1/partner/properties/mine";
    @Autowired MockMvc mvc;
    @MockitoBean PropertyLifecycleService lifecycleService;
    @MockitoBean PropertyService service;
    @MockitoBean JwtDecoder decoder;
    @MockitoBean AuthenticationManager authenticationManager;
    ResultActions asRole(MockHttpServletRequestBuilder req,String role)throws Exception{
        String token="mine-"+role;
        when(decoder.decode(token)).thenReturn(Jwt.withTokenValue(token).header("alg","HS256")
            .subject("actor@example.com").claim("role",role).build());
        if (role.equals("ADMIN")) req.with(r -> { r.setRequestURI(r.getRequestURI().replace("/api/v1/partner/properties", "/api/v1/admin/properties")); return r; });
        return mvc.perform(req.header("Authorization","Bearer "+token));
    }
    PropertyResponse response(){return new PropertyResponse(19L,7L,"StayNest","HOMESTAY",null,
        "Da Lat","12 Example",null,null,null,"PENDING",null,null);}
    @Test void partnerListDefaultsReturnPageAndSafeData()throws Exception{
        when(service.listMine(0,10,null)).thenReturn(ResultPageDTO.of(List.of(response()),0,10,1));
        asRole(get(URL),"PARTNER").andExpect(status().isOk()).andExpect(jsonPath("$.data.content[0].partnerId").value(7))
            .andExpect(jsonPath("$.data.content[0].status").value("PENDING"))
            .andExpect(jsonPath("$.data.content[0].moderationNote").doesNotExist())
            .andExpect(jsonPath("$.data.meta.totalElements").value(1));
        verify(service).listMine(0,10,null);
    }
    @Test void adminListPassesTypedFilterAndPagination()throws Exception{
        when(service.listMine(1,5,7L)).thenReturn(ResultPageDTO.of(List.of(),1,5,1));
        asRole(get(URL).param("partnerId","7").param("page","1").param("size","5"),"ADMIN")
            .andExpect(status().isOk());verify(service).listMine(1,5,7L);
    }
    @Test void privateDetailPassesIdAndReturnsDto()throws Exception{
        when(service.getMineById(19L)).thenReturn(response());
        asRole(get(URL+"/19"),"PARTNER").andExpect(status().isOk()).andExpect(jsonPath("$.data.id").value(19));
        verify(service).getMineById(19L);
    }
    @Test void bothRoutesDenyAnonymous()throws Exception{
        mvc.perform(get(URL)).andExpect(status().isUnauthorized());
        mvc.perform(get(URL+"/19")).andExpect(status().isUnauthorized());verifyNoInteractions(service);
    }
    @Test void bothRoutesDenyGuest()throws Exception{
        asRole(get(URL),"GUEST").andExpect(status().isForbidden());
        asRole(get(URL+"/19"),"GUEST").andExpect(status().isForbidden());verifyNoInteractions(service);
    }
    @Test void wrongOwnerOrAbsentDetailIs404()throws Exception{
        when(service.getMineById(99L)).thenThrow(new ResourceNotFoundException("Không tìm thấy chỗ nghỉ"));
        asRole(get(URL+"/99"),"PARTNER").andExpect(status().isNotFound()).andExpect(jsonPath("$.statusCode").value(404));
    }
    @Test void invalidPageTypeIs400BeforeService()throws Exception{
        asRole(get(URL).param("page","abc"),"PARTNER").andExpect(status().isBadRequest());verifyNoInteractions(service);
    }
    @Test void invalidIdTypeIs400BeforeService()throws Exception{
        asRole(get(URL+"/abc"),"PARTNER").andExpect(status().isBadRequest());verifyNoInteractions(service);
    }
    @Test void partnerFilterRejectedByBusinessRuleIs400()throws Exception{
        when(service.listMine(0,10,7L)).thenThrow(new InvalidRequestException("Partner không được chỉ định partnerId"));
        asRole(get(URL).param("partnerId","7"),"PARTNER").andExpect(status().isBadRequest());
    }
    @Test void adminMissingFilterTargetIs404()throws Exception{
        when(service.listMine(0,10,999L)).thenThrow(new ResourceNotFoundException("Không tìm thấy Partner"));
        asRole(get(URL).param("partnerId","999"),"ADMIN").andExpect(status().isNotFound());
    }
}
