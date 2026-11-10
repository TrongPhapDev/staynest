package vn.staynest.feature.stats;

import vn.staynest.feature.stats.admin.StatsAdminController;

import java.math.BigDecimal;
import java.util.*;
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
import vn.staynest.security.SecurityConfig;
import vn.staynest.exception.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(StatsAdminController.class)
@Import({SecurityConfig.class,GlobalExceptionHandler.class,UploadProperties.class})
class AdminStatsHttpTest {
    @Autowired MockMvc mvc;
    @MockitoBean AdminStatsService service;
    @MockitoBean JwtDecoder decoder;
    @MockitoBean AuthenticationManager manager;
    org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder call(String role) {return get("/api/v1/admin/stats").param("from","2026-10-01T00:00:00Z").param("to","2026-11-01T00:00:00Z").with(authentication(UsernamePasswordAuthenticationToken.authenticated("admin@example.com","test",List.of(new SimpleGrantedAuthority("ROLE_"+role)))));}
    @Test void adminGetsScalarSummaryWithoutContactsOrFinancialReferences() throws Exception {
        when(service.report(anyString(),anyString())).thenReturn(new AdminStatsResponse(java.time.Instant.parse("2026-10-01T00:00:00Z"),java.time.Instant.parse("2026-11-01T00:00:00Z"),java.time.Instant.now(),"VND",Map.of(),BigDecimal.ZERO,BigDecimal.TEN,BigDecimal.TEN.negate()));
        mvc.perform(call("ADMIN")).andExpect(status().isOk()).andExpect(jsonPath("$.data.netCollected").value(-10)).andExpect(jsonPath("$.data.currency").value("VND")).andExpect(jsonPath("$.data.contactEmail").doesNotExist()).andExpect(jsonPath("$.data.payments").doesNotExist());
    }
    @Test void anonymousAndNonAdminRolesAreBlockedBeforeService() throws Exception {mvc.perform(get("/api/v1/admin/stats")).andExpect(status().isUnauthorized());for(String role:List.of("GUEST","PARTNER","OTHER")) {mvc.perform(call(role)).andExpect(status().isForbidden());}verifyNoInteractions(service);}
    @Test void missingRequiredRangeAndInvalidRangeReturn400() throws Exception {
        mvc.perform(get("/api/v1/admin/stats").with(authentication(UsernamePasswordAuthenticationToken.authenticated("admin@example.com","test",List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))))).andExpect(status().isBadRequest());verifyNoInteractions(service);
        doThrow(new InvalidRequestException("Sai khoảng ngày")).when(service).report(anyString(),anyString());mvc.perform(call("ADMIN")).andExpect(status().isBadRequest());
    }
}
