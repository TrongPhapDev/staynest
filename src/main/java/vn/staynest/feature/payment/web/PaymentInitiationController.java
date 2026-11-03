package vn.staynest.feature.payment.web;

import vn.staynest.feature.payment.*;

import jakarta.validation.Valid;
import java.time.LocalDateTime;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.staynest.dto.ApiResponse;
import vn.staynest.feature.payment.dto.*;

@RestController
@RequestMapping("/api/v1/payments")
public class PaymentInitiationController {
    private final PaymentInitiationService service;

    public PaymentInitiationController(PaymentInitiationService service) {
        this.service = service;
    }

    @PostMapping("/booking/{bookingId}/resume")
    public ResponseEntity<ApiResponse<PaymentInitiationResponse>> resume(@PathVariable Long bookingId) {
        var result = service.resume(bookingId);
        return ResponseEntity.status(result.httpStatus()).body(new ApiResponse<>(result.httpStatus(), result.response(),
                result.httpStatus() == 202 ? "Đang chờ liên kết thanh toán" : "Tiếp tục lượt thanh toán đang chờ", LocalDateTime.now()));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<PaymentInitiationResponse>> initiate(
            @Valid @RequestBody InitiatePaymentRequest request,
            @RequestHeader("Idempotency-Key") String key) {
        var result = service.initiate(request, key);
        return ResponseEntity.status(result.httpStatus()).body(new ApiResponse<>(result.httpStatus(), result.response(),
                result.httpStatus() == 202 ? "Chưa xác định kết quả khởi tạo; gửi lại cùng key để đối chiếu"
                        : "Đã xử lý yêu cầu khởi tạo thanh toán",
                LocalDateTime.now()));
    }
}
