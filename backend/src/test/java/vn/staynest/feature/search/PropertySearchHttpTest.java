package vn.staynest.feature.search;

import vn.staynest.feature.search.catalog.PropertySearchPublicController;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import vn.staynest.config.UploadProperties;
import vn.staynest.dto.ResultPageDTO;
import vn.staynest.exception.*;
import vn.staynest.security.SecurityConfig;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(PropertySearchPublicController.class)
@Import({SecurityConfig.class,GlobalExceptionHandler.class,UploadProperties.class})
class PropertySearchHttpTest {
    @Autowired MockMvc mvc;
    @MockitoBean PropertySearchService service;
    @MockitoBean JwtDecoder decoder;
    @MockitoBean AuthenticationManager authenticationManager;
    MockHttpServletRequestBuilder valid() {
        return get("/api/v1/public/properties/search").param("city","Hanoi").param("checkIn","2026-11-01")
                .param("checkOut","2026-11-04").param("adults","4").param("rooms","2");
    }
    @Test void anonymousCanReadSearchWithWrappedPage() throws Exception {
        when(service.search(any())).thenReturn(ResultPageDTO.of(List.of(),0,10,0));
        mvc.perform(valid()).andExpect(status().isOk()).andExpect(jsonPath("$.statusCode").value(200))
                .andExpect(jsonPath("$.data.meta.totalElements").value(0)).andExpect(jsonPath("$.data.content").isEmpty());
        verify(service).search(argThat(r->r.rooms()==2 && r.checkIn().toString().equals("2026-11-01")));
    }
    @Test void optionalFiltersAndCommaSortBindToRecord() throws Exception {
        when(service.search(any())).thenReturn(ResultPageDTO.of(List.of(),1,2,0));
        mvc.perform(valid().param("children","1").param("propertyType","HOTEL").param("starRating","5")
                .param("minTotalPrice","0").param("maxTotalPrice","2000000").param("page","1").param("size","2")
                .param("sort","totalPrice,asc")).andExpect(status().isOk());
        verify(service).search(argThat(r->r.sort().equals("totalPrice,asc") && r.propertyType().name().equals("HOTEL") && r.page()==1));
    }
    @Test void missingRequiredQueryFieldsAre400() throws Exception {
        mvc.perform(get("/api/v1/public/properties/search")).andExpect(status().isBadRequest()); verifyNoInteractions(service);
    }
    @Test void malformedDateNumberAndEnumAre400() throws Exception {
        mvc.perform(valid().with(request->{request.setParameter("checkIn","bad-date");return request;})).andExpect(status().isBadRequest());
        mvc.perform(valid().param("children","oops")).andExpect(status().isBadRequest());
        mvc.perform(valid().param("propertyType","CASTLE")).andExpect(status().isBadRequest()); verifyNoInteractions(service);
    }
    @Test void fieldBoundsRejectedBeforeService() throws Exception {
        mvc.perform(valid().param("children","-1")).andExpect(status().isBadRequest());
        mvc.perform(valid().param("size","51")).andExpect(status().isBadRequest()); verifyNoInteractions(service);
    }
    @Test void serviceCrossFieldErrorRemains400() throws Exception {
        when(service.search(any())).thenThrow(new InvalidRequestException("Ngày không hợp lệ"));
        mvc.perform(valid()).andExpect(status().isBadRequest()).andExpect(jsonPath("$.statusCode").value(400));
    }
    @Test void postDoesNotBecomePublicSearchMutation() throws Exception {
        mvc.perform(post("/api/v1/public/properties/search")).andExpect(status().isUnauthorized()); verifyNoInteractions(service);
    }
}
