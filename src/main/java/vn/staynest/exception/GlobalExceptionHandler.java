package vn.staynest.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import vn.staynest.dto.ApiResponse;

import java.util.stream.Collectors;

                                                            
                                                   
@RestControllerAdvice
public class GlobalExceptionHandler {

                                                
        @ExceptionHandler(ResourceNotFoundException.class)
        public ResponseEntity<ApiResponse<Void>> handleNotFound(ResourceNotFoundException ex) {
                return ResponseEntity
                                .status(HttpStatus.NOT_FOUND)       
                                .body(ApiResponse.error(404, ex.getMessage()));
        }

                                                               
        @ExceptionHandler(DuplicateResourceException.class)
        public ResponseEntity<ApiResponse<Void>> handleDuplicate(DuplicateResourceException ex) {
                return ResponseEntity
                                .status(HttpStatus.CONFLICT)       
                                .body(ApiResponse.error(409, ex.getMessage()));
        }

                                             
        @ExceptionHandler(InvalidRequestException.class)
        public ResponseEntity<ApiResponse<Void>> handleInvalidRequest(InvalidRequestException ex) {
                return ResponseEntity
                                .status(HttpStatus.BAD_REQUEST)       
                                .body(ApiResponse.error(400, ex.getMessage()));
        }

                                                        
        @ExceptionHandler(InsufficientRoomsException.class)
        public ResponseEntity<ApiResponse<Void>> handleInsufficientRooms(InsufficientRoomsException ex) {
                return ResponseEntity
                                .status(HttpStatus.CONFLICT)       
                                .body(ApiResponse.error(409, ex.getMessage()));
        }

                                                                                
                                                                           
        @ExceptionHandler(MethodArgumentNotValidException.class)
        public ResponseEntity<ApiResponse<Void>> handleValidation(MethodArgumentNotValidException ex) {
                                                         
                                                                                          
                String message = ex.getBindingResult()
                                .getFieldErrors()
                                .stream()
                                .map(err -> err.getField() + ": " + err.getDefaultMessage())
                                .collect(Collectors.joining("; "));

                return ResponseEntity
                                .status(HttpStatus.BAD_REQUEST)       
                                .body(ApiResponse.error(400, message));
        }

                                                  
        @ExceptionHandler(Exception.class)
        public ResponseEntity<ApiResponse<Void>> handleGeneral(Exception ex) {
                return ResponseEntity
                                .status(HttpStatus.INTERNAL_SERVER_ERROR)       
                                .body(ApiResponse.error(500, "Internal server error: " + ex.getMessage()));
        }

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

        @ExceptionHandler(AccessDeniedException.class)
        public ResponseEntity<ApiResponse<Void>> handleAccessDenied(AccessDeniedException ex) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                                .body(ApiResponse.error(403, "Bạn không có quyền truy cập"));
        }

        @ExceptionHandler(HttpMessageNotReadableException.class)
        public ResponseEntity<ApiResponse<Void>> handleUnreadabeBody(HttpMessageNotReadableException ex) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                                .body(ApiResponse.error(400, "Nội dung yêu cầu không hợp lệ"));
        }

        @ExceptionHandler(ResourceConflictException.class)
        public ResponseEntity<ApiResponse<Void>> handleResourceConflict(ResourceConflictException ex) {
                return ResponseEntity.status(HttpStatus.CONFLICT)
                                .body(ApiResponse.error(409, ex.getMessage()));
        }

        @ExceptionHandler(org.springframework.web.bind.MissingServletRequestParameterException.class)
        public ResponseEntity<ApiResponse<Void>> handleMissingParameter(
                        org.springframework.web.bind.MissingServletRequestParameterException ex) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                                .body(ApiResponse.error(400, "Thiếu tham số truy vấn bắt buộc"));
        }

        @ExceptionHandler(MethodArgumentTypeMismatchException.class)
        public ResponseEntity<ApiResponse<Void>> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                                .body(ApiResponse.error(400, "Tham số truy vấn hoặc đường dẫn không hợp lệ"));
        }
}
