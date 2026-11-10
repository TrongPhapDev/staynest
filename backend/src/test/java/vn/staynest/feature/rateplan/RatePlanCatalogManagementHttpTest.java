package vn.staynest.feature.rateplan;

import vn.staynest.feature.rateplan.catalog.RatePlanPublicController;
import vn.staynest.feature.rateplan.partner.RatePlanPartnerController;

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
import vn.staynest.feature.rateplan.dto.*;
import vn.staynest.feature.cancellationpolicy.dto.CancellationPolicyPublicResponse;
import vn.staynest.security.SecurityConfig;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({RatePlanPartnerController.class, RatePlanPublicController.class})
@Import({SecurityConfig.class,GlobalExceptionHandler.class,UploadProperties.class})
class RatePlanCatalogManagementHttpTest {
    static final String URL="/api/v1/public/rate-plans";
    static final String FORM="""
        {"cancellationPolicyId":11,"name":"Saver","isRefundable":false,"priceModifierPercent":-10,"status":"INACTIVE"}
        """;
    @Autowired MockMvc mvc;
    @MockitoBean RatePlanService service;
    @MockitoBean RatePlanCatalogService catalog;
    @MockitoBean JwtDecoder decoder;
    @MockitoBean AuthenticationManager authenticationManager;
    ResultActions asRole(MockHttpServletRequestBuilder request,String role)throws Exception{
        String token="rate-manage-"+role;when(decoder.decode(token)).thenReturn(Jwt.withTokenValue(token).header("alg","HS256")
            .subject("owner@example.com").claim("role",role).build());if (role.equals("ADMIN")) request.with(r -> { r.setRequestURI(r.getRequestURI().replace("/api/v1/partner/", "/api/v1/admin/")); return r; });
        return mvc.perform(request.header("Authorization","Bearer "+token));
    }
    RatePlanPublicResponse response(){return new RatePlanPublicResponse(41L,31L,"Saver",false,new BigDecimal("-10.00"),new BigDecimal("450000"),"VND",
        new CancellationPolicyPublicResponse(11L,"Flexible",24,new BigDecimal("50.00")));}
    @Test void anonymousListUsesDefaultsAndSafeDtoWithReferencePrice()throws Exception{
        when(catalog.list(31L,0,10)).thenReturn(ResultPageDTO.of(List.of(response()),0,10,1));
        mvc.perform(get(URL).param("roomTypeId","31")).andExpect(status().isOk()).andExpect(jsonPath("$.data.content[0].referenceNightlyPrice").value(450000))
            .andExpect(jsonPath("$.data.content[0].currency").value("VND")).andExpect(jsonPath("$.data.content[0].status").doesNotExist())
            .andExpect(jsonPath("$.data.content[0].createdAt").doesNotExist()).andExpect(jsonPath("$.data.content[0].roomType").doesNotExist())
            .andExpect(jsonPath("$.data.content[0].cancellationPolicy.status").doesNotExist()).andExpect(jsonPath("$.data.meta.totalElements").value(1));
    }
    @Test void numericDetailIsPublicAndIncludesPolicyTerms()throws Exception{
        when(catalog.getById(41L)).thenReturn(response());mvc.perform(get(URL+"/41")).andExpect(status().isOk())
            .andExpect(jsonPath("$.data.isRefundable").value(false)).andExpect(jsonPath("$.data.cancellationPolicy.freeCancelBeforeHours").value(24));
    }
    @Test void hiddenDetailIs404EvenForAdmin()throws Exception{
        when(catalog.getById(41L)).thenThrow(new ResourceNotFoundException("Không tìm thấy gói giá"));
        asRole(get(URL+"/41"),"ADMIN").andExpect(status().isNotFound());verifyNoInteractions(service);
    }
    @Test void parentFilterRequiredAndTypesAndOverflowAre400()throws Exception{
        mvc.perform(get(URL)).andExpect(status().isBadRequest());mvc.perform(get(URL).param("roomTypeId","x")).andExpect(status().isBadRequest());
        mvc.perform(get(URL+"/999999999999999999999")).andExpect(status().isBadRequest());verifyNoInteractions(catalog);
    }
    @Test void listPassesPageAndParent404()throws Exception{
        when(catalog.list(31L,1,5)).thenThrow(new ResourceNotFoundException("Không tìm thấy loại phòng"));
        mvc.perform(get(URL).param("roomTypeId","31").param("page","1").param("size","5")).andExpect(status().isNotFound());verify(catalog).list(31L,1,5);
    }
    @Test void mineNeverMatchesPublicDetail()throws Exception{
        mvc.perform(get("/api/v1/partner/rate-plans/mine").param("roomTypeId","31")).andExpect(status().isUnauthorized());
        asRole(get("/api/v1/partner/rate-plans/mine").param("roomTypeId","31"),"GUEST").andExpect(status().isForbidden());verifyNoInteractions(catalog,service);
    }
    @Test void partnerPatchParsesFullFormWithoutRoomParent()throws Exception{
        var dto=new UpdateRatePlanRequest(11L,"Saver",false,new BigDecimal("-10"),RatePlan.RateStatus.INACTIVE);
        when(service.update(41L,dto)).thenReturn(new RatePlanResponse(41L,31L,11L,"Saver",false,new BigDecimal("-10.00"),"INACTIVE",null,null));
        asRole(patch("/api/v1/partner/rate-plans"+"/41").contentType(MediaType.APPLICATION_JSON).content(FORM),"PARTNER").andExpect(status().isOk())
            .andExpect(jsonPath("$.data.roomTypeId").value(31)).andExpect(jsonPath("$.data.status").value("INACTIVE"));verify(service).update(41L,dto);
    }
    @Test void adminCanPatchAndDelete()throws Exception{
        asRole(patch("/api/v1/partner/rate-plans"+"/41").contentType(MediaType.APPLICATION_JSON).content(FORM),"ADMIN").andExpect(status().isOk());
        asRole(delete("/api/v1/partner/rate-plans"+"/41"),"ADMIN").andExpect(status().isOk()).andExpect(jsonPath("$.data").isEmpty());verify(service).delete(41L);
    }
    @Test void anonymousAndGuestCannotMutate()throws Exception{
        mvc.perform(patch("/api/v1/partner/rate-plans"+"/41").contentType(MediaType.APPLICATION_JSON).content(FORM)).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/v1/partner/rate-plans"+"/41")).andExpect(status().isUnauthorized());
        asRole(patch("/api/v1/partner/rate-plans"+"/41").contentType(MediaType.APPLICATION_JSON).content("{"),"GUEST").andExpect(status().isForbidden());
        asRole(delete("/api/v1/partner/rate-plans"+"/41"),"GUEST").andExpect(status().isForbidden());verifyNoInteractions(service);
    }
    @Test void invalidOrIncompletePatchIs400BeforeService()throws Exception{
        for(String bad:List.of("{","{}",FORM.replace("Saver"," "),FORM.replace("\"isRefundable\":false,",""),
            FORM.replace("\"priceModifierPercent\":-10,",""),FORM.replace("\"priceModifierPercent\":-10","\"priceModifierPercent\":1.001"),
            FORM.replace("\"priceModifierPercent\":-10","\"priceModifierPercent\":100.01"),FORM.replace("INACTIVE","PENDING"))){
            asRole(patch("/api/v1/partner/rate-plans"+"/41").contentType(MediaType.APPLICATION_JSON).content(bad),"PARTNER").andExpect(status().isBadRequest());
        }
        verifyNoInteractions(service);
    }
    @Test void wrongOwner404AndReferencedDelete409DoNotExposeSqlCause()throws Exception{
        doThrow(new ResourceNotFoundException("Không tìm thấy gói giá")).when(service).delete(41L);
        asRole(delete("/api/v1/partner/rate-plans"+"/41"),"PARTNER").andExpect(status().isNotFound());
        doThrow(new ResourceConflictException("Đang được tham chiếu",new RuntimeException("secret SQL"))).when(service).delete(41L);
        asRole(delete("/api/v1/partner/rate-plans"+"/41"),"PARTNER").andExpect(status().isConflict())
            .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("secret SQL"))));
    }
    @Test void serviceIdValidationAndBadMutationIdMapTo400()throws Exception{
        when(catalog.getById(0L)).thenThrow(new InvalidRequestException("id dương"));mvc.perform(get(URL+"/0")).andExpect(status().isBadRequest());
        asRole(delete("/api/v1/partner/rate-plans"+"/abc"),"PARTNER").andExpect(status().isBadRequest());
    }
}
