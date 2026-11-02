package vn.staynest.exception;

import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.authentication.BadCredentialsException;
import vn.staynest.dto.ApiResponse;

@RestControllerAdvice
@org.springframework.core.annotation.Order(-1)
public class AuthExceptionHandler {
        @ExceptionHandler(BadCredentialsException.class)
        public ResponseEntity<ApiResponse<Void>> handleBadCredentials(BadCredentialsException ex) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                                .body(ApiResponse.error(401, "Email hoặc mật khẩu không đúng"));
        }

        @ExceptionHandler(InvalidRefreshTokenException.class)
        public ResponseEntity<ApiResponse<Void>> handleInvalidRefreshToken(
                        InvalidRefreshTokenException ex) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)            
                                .body(ApiResponse.error(401, ex.getMessage()));
        }

        @ExceptionHandler(org.springframework.security.authentication.AccountStatusException.class)
        public ResponseEntity<ApiResponse<Void>> handleAccountStatus(
                        org.springframework.security.authentication.AccountStatusException ex) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                                .body(ApiResponse.error(401, "Thông tin đăng nhập không hợp lệ"));
        }
}
