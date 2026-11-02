package vn.staynest.feature.payment;

import vn.staynest.feature.payment.web.RefundAdminController;

import java.math.BigDecimal;
import java.util.List;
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
import vn.staynest.exception.*;
import vn.staynest.security.SecurityConfig;
import vn.staynest.feature.payment.dto.RefundProgressResponse;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(RefundAdminController.class)
@Import({SecurityConfig.class,GlobalExceptionHandler.class,UploadProperties.class})
class RefundAdminHttpTest {
    @Autowired MockMvc mvc;
    @MockitoBean RefundService service;
    @MockitoBean JwtDecoder decoder;
    @MockitoBean AuthenticationManager manager;
    org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder call(String role,String id) {
        return post("/api/v1/admin/payments/"+id+"/refund-retry").with(authentication(UsernamePasswordAuthenticationToken.authenticated("admin@example.com","test",List.of(new SimpleGrantedAuthority("ROLE_"+role)))));
    }
    @Test void adminGetsMatching200Or202WrapperAndOnlySafeProgressFields() throws Exception {
        for(int code:List.of(200,202)) {
            var response=new RefundProgressResponse(2L,1L,code==202?Payment.PaymentStatus.REFUND_PENDING:Payment.PaymentStatus.REFUND_FAILED,BigDecimal.TEN,"VND",null);
            when(service.retryAsAdmin(2L)).thenReturn(new RefundService.Result(code,response));
            mvc.perform(call("ADMIN","2")).andExpect(status().is(code)).andExpect(jsonPath("$.statusCode").value(code)).andExpect(jsonPath("$.data.refundAmount").value(10))
                    .andExpect(jsonPath("$.data.refundRef").doesNotExist()).andExpect(jsonPath("$.data.transactionRef").doesNotExist()).andExpect(jsonPath("$.data.booking").doesNotExist());
        }
    }
    @Test void anonymousAndEveryNonAdminRoleAreRejectedBeforeService() throws Exception {
        mvc.perform(post("/api/v1/admin/payments/2/refund-retry")).andExpect(status().isUnauthorized());
        for(String role:List.of("GUEST","PARTNER","OTHER")) {mvc.perform(call(role,"2")).andExpect(status().isForbidden());}verifyNoInteractions(service);
    }
    @Test void allNonemptyBodiesAndMalformedIdAre400() throws Exception {
        for(String body:List.of("{}","{\"amount\":1}","{\"refundRef\":\"new\"}","{\"status\":\"REFUNDED\"}","garbage")) {mvc.perform(call("ADMIN","2").contentType("application/json").content(body)).andExpect(status().isBadRequest());}
        mvc.perform(call("ADMIN","abc")).andExpect(status().isBadRequest());verifyNoInteractions(service);
    }
    @Test void missingConflictAndUnavailableReturnSafeStatus() throws Exception {
        when(service.retryAsAdmin(2L)).thenThrow(new ResourceNotFoundException("Không tìm thấy payment"));mvc.perform(call("ADMIN","2")).andExpect(status().isNotFound());
        doThrow(new ResourceConflictException("Không thể retry")).when(service).retryAsAdmin(2L);mvc.perform(call("ADMIN","2")).andExpect(status().isConflict());
        doThrow(new PaymentUnavailableException()).when(service).retryAsAdmin(2L);mvc.perform(call("ADMIN","2")).andExpect(status().isServiceUnavailable());
    }
}
