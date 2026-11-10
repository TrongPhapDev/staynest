package vn.staynest.feature.rateplan;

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
import vn.staynest.security.SecurityConfig;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(RatePlanPartnerController.class)
@Import({SecurityConfig.class,GlobalExceptionHandler.class,UploadProperties.class})
class RatePlanHttpTest {
    static final String URL="/api/v1/partner/rate-plans";
    static final String FORM="""
        {"roomTypeId":31,"cancellationPolicyId":11,"name":"Saver","isRefundable":false,"priceModifierPercent":-10,"status":"ACTIVE"}
        """;
    @Autowired MockMvc mvc;
    @MockitoBean RatePlanService service;
    @MockitoBean JwtDecoder decoder;
    @MockitoBean AuthenticationManager authenticationManager;
    ResultActions asRole(MockHttpServletRequestBuilder request,String role)throws Exception{
        String token="rate-"+role;
        when(decoder.decode(token)).thenReturn(Jwt.withTokenValue(token).header("alg","HS256").subject("owner@example.com").claim("role",role).build());
        if (role.equals("ADMIN")) request.with(r -> { r.setRequestURI(r.getRequestURI().replace("/api/v1/partner/", "/api/v1/admin/")); return r; });
        return mvc.perform(request.header("Authorization","Bearer "+token));
    }
    RatePlanResponse response(){return new RatePlanResponse(41L,31L,11L,"Saver",false,new BigDecimal("-10.00"),"ACTIVE",null,null);}
    @Test void partnerCreateAcceptsFalseAndReturns201WithScalarDto()throws Exception{
        var expected=new CreateRatePlanRequest(31L,11L,"Saver",false,new BigDecimal("-10"),RatePlan.RateStatus.ACTIVE);
        when(service.create(expected)).thenReturn(response());
        asRole(post(URL).contentType(MediaType.APPLICATION_JSON).content(FORM),"PARTNER").andExpect(status().isCreated())
            .andExpect(jsonPath("$.data.id").value(41)).andExpect(jsonPath("$.data.isRefundable").value(false))
            .andExpect(jsonPath("$.data.priceModifierPercent").value(-10)).andExpect(jsonPath("$.data.roomType").doesNotExist())
            .andExpect(jsonPath("$.data.cancellationPolicy").doesNotExist()).andExpect(jsonPath("$.data.partner").doesNotExist());
        verify(service).create(expected);
    }
    @Test void omittedOrNullModifierDefaultsToZero()throws Exception{
        var expected=new CreateRatePlanRequest(31L,11L,"Saver",false,BigDecimal.ZERO,RatePlan.RateStatus.ACTIVE);
        for(String form:List.of(FORM.replace("\"priceModifierPercent\":-10,",""),FORM.replace("\"priceModifierPercent\":-10","\"priceModifierPercent\":null"))){
            asRole(post(URL).contentType(MediaType.APPLICATION_JSON).content(form),"PARTNER").andExpect(status().isCreated());
        }
        verify(service,times(2)).create(expected);
    }
    @Test void missingRefundableIsRejectedRatherThanAssumedFalse()throws Exception{
        asRole(post(URL).contentType(MediaType.APPLICATION_JSON).content(FORM.replace("\"isRefundable\":false,","")),"PARTNER")
            .andExpect(status().isBadRequest());verifyNoInteractions(service);
    }
    @Test void adminCanCreateAndInspectMine()throws Exception{
        when(service.listMine(31L,1,5)).thenReturn(ResultPageDTO.of(List.of(),1,5,1));
        asRole(post(URL).contentType(MediaType.APPLICATION_JSON).content(FORM),"ADMIN").andExpect(status().isCreated());
        asRole(get(URL+"/mine").param("roomTypeId","31").param("page","1").param("size","5"),"ADMIN").andExpect(status().isOk());
        verify(service).listMine(31L,1,5);
    }
    @Test void mineDefaultsAndResponseShape()throws Exception{
        when(service.listMine(31L,0,10)).thenReturn(ResultPageDTO.of(List.of(response()),0,10,1));
        asRole(get(URL+"/mine").param("roomTypeId","31"),"PARTNER").andExpect(status().isOk())
            .andExpect(jsonPath("$.data.meta.totalElements").value(1)).andExpect(jsonPath("$.data.content[0].cancellationPolicyId").value(11));
    }
    @Test void anonymousIsDeniedForBothRoutes()throws Exception{
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(FORM)).andExpect(status().isUnauthorized());
        mvc.perform(get(URL+"/mine").param("roomTypeId","31")).andExpect(status().isUnauthorized());verifyNoInteractions(service);
    }
    @Test void guestDeniedEvenBeforeMalformedBodyIsParsed()throws Exception{
        asRole(post(URL).contentType(MediaType.APPLICATION_JSON).content("{"),"GUEST").andExpect(status().isForbidden());
        asRole(get(URL+"/mine").param("roomTypeId","31"),"GUEST").andExpect(status().isForbidden());verifyNoInteractions(service);
    }
    @Test void invalidInputsAre400BeforeService()throws Exception{
        for(String bad:List.of("{","{}",FORM.replace("Saver"," "),FORM.replace("Saver","x".repeat(151)),
            FORM.replace("\"roomTypeId\":31","\"roomTypeId\":0"),FORM.replace("\"cancellationPolicyId\":11","\"cancellationPolicyId\":null"),
            FORM.replace("\"priceModifierPercent\":-10","\"priceModifierPercent\":-100.01"),
            FORM.replace("\"priceModifierPercent\":-10","\"priceModifierPercent\":100.01"),
            FORM.replace("\"priceModifierPercent\":-10","\"priceModifierPercent\":1.001"),FORM.replace("ACTIVE","PENDING"))){
            asRole(post(URL).contentType(MediaType.APPLICATION_JSON).content(bad),"PARTNER").andExpect(status().isBadRequest());
        }
        verifyNoInteractions(service);
    }
    @Test void missingOrMalformedRoomFilterIs400()throws Exception{
        asRole(get(URL+"/mine"),"PARTNER").andExpect(status().isBadRequest());
        asRole(get(URL+"/mine").param("roomTypeId","abc"),"PARTNER").andExpect(status().isBadRequest());
        asRole(get(URL+"/mine").param("roomTypeId","31").param("page","x"),"PARTNER").andExpect(status().isBadRequest());verifyNoInteractions(service);
    }
    @Test void serviceInvalidPageAndWrongOwnerMapCorrectly()throws Exception{
        when(service.listMine(31L,-1,10)).thenThrow(new InvalidRequestException("page >= 0"));
        asRole(get(URL+"/mine").param("roomTypeId","31").param("page","-1"),"PARTNER").andExpect(status().isBadRequest());
        when(service.create(any())).thenThrow(new ResourceNotFoundException("Không tìm thấy loại phòng"));
        asRole(post(URL).contentType(MediaType.APPLICATION_JSON).content(FORM),"PARTNER").andExpect(status().isNotFound());
    }
    @Test void inactivePolicyOrLockConflictDoesNotExposeCause()throws Exception{
        when(service.create(any())).thenThrow(new ResourceConflictException("Chính sách phải ACTIVE",new RuntimeException("secret SQL")));
        asRole(post(URL).contentType(MediaType.APPLICATION_JSON).content(FORM),"PARTNER").andExpect(status().isConflict())
            .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("secret SQL"))));
    }
    @Test void revokedActorIs403DespiteJwtRole()throws Exception{
        when(service.listMine(31L,0,10)).thenThrow(new org.springframework.security.access.AccessDeniedException("revoked"));
        asRole(get(URL+"/mine").param("roomTypeId","31"),"PARTNER").andExpect(status().isForbidden());
    }
}
