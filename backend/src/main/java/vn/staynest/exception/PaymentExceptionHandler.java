package vn.staynest.exception;

import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.authentication.BadCredentialsException;
import vn.staynest.dto.ApiResponse;

@RestControllerAdvice
@org.springframework.core.annotation.Order(-1)
public class PaymentExceptionHandler {
        @ExceptionHandler(PaymentUnavailableException.class)
        public ResponseEntity<ApiResponse<Void>> handlePaymentUnavailable(PaymentUnavailableException ex) {
                return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                                .body(ApiResponse.error(503, ex.getMessage()));
        }

        @ExceptionHandler(ActivePaymentConflictException.class)
        public ResponseEntity<ApiResponse<java.util.Map<String, Long>>> handleActivePayment(ActivePaymentConflictException ex) {
                return ResponseEntity.status(HttpStatus.CONFLICT).body(new ApiResponse<>(409,
                                java.util.Map.of("activePaymentId", ex.getActivePaymentId()), ex.getMessage(), java.time.LocalDateTime.now()));
        }
}
