package vn.staynest.feature.payment.guest;

import vn.staynest.feature.payment.*;

import jakarta.validation.Valid;
import java.time.Instant;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.staynest.dto.ApiResponse;
import vn.staynest.feature.payment.dto.*;

import vn.staynest.security.ApiPaths;

@RestController
@RequestMapping(ApiPaths.GUEST + "/payments")
public class PaymentInitiationGuestController {
    private final PaymentInitiationService service;

    public PaymentInitiationGuestController(PaymentInitiationService service) {
        this.service = service;
    }

    @PostMapping("/booking/{bookingId}/resume")
    public ResponseEntity<ApiResponse<PaymentInitiationResponse>> resume(@PathVariable Long bookingId) {
        var result = service.resume(bookingId);
        return ResponseEntity.status(result.httpStatus()).body(new ApiResponse<>(result.httpStatus(), result.response(),
                result.httpStatus() == 202 ? "Đang chờ liên kết thanh toán" : "Tiếp tục lượt thanh toán đang chờ", Instant.now()));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<PaymentInitiationResponse>> initiate(
            @Valid @RequestBody InitiatePaymentRequest request,
            @RequestHeader("Idempotency-Key") String key) {
        var result = service.initiate(request, key);
        return ResponseEntity.status(result.httpStatus()).body(new ApiResponse<>(result.httpStatus(), result.response(),
                result.httpStatus() == 202 ? "Chưa xác định kết quả khởi tạo; gửi lại cùng key để đối chiếu"
                        : "Đã xử lý yêu cầu khởi tạo thanh toán",
                Instant.now()));
    }
}
