package vn.staynest.feature.payment.web;

import vn.staynest.feature.payment.*;

import java.time.LocalDateTime;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.staynest.dto.ApiResponse;
import vn.staynest.exception.InvalidRequestException;
import vn.staynest.feature.payment.dto.RefundProgressResponse;

@RestController
@RequestMapping("/api/v1/admin/payments")
public class RefundAdminController {
    private final RefundService service;

    public RefundAdminController(RefundService service) {
        this.service = service;
    }

    @PostMapping("/{paymentId}/refund-retry")
    public ResponseEntity<ApiResponse<RefundProgressResponse>> retry(@PathVariable Long paymentId,
            @RequestBody(required = false) String body) {
        if (body != null && !body.isBlank()) {
            throw new InvalidRequestException("Retry hoàn tiền không nhận body; ref và số tiền lấy từ DB");
        }
        var result = service.retryAsAdmin(paymentId);
        return ResponseEntity.status(result.httpStatus()).body(new ApiResponse<>(result.httpStatus(), result.response(),
                result.httpStatus() == 202 ? "Chưa xác định kết quả hoàn tiền; theo dõi lịch sử thanh toán"
                        : "Đã xử lý yêu cầu retry; kiểm tra paymentStatus",
                LocalDateTime.now()));
    }
}
