package vn.staynest.feature.payment.web;

import vn.staynest.feature.payment.*;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.staynest.dto.ApiResponse;
import vn.staynest.feature.payment.dto.PaymentHistoryResponse;

@RestController
@RequestMapping("/api/v1/payments")
public class PaymentHistoryController {
    private final PaymentHistoryService service;

    public PaymentHistoryController(PaymentHistoryService service) {
        this.service = service;
    }

    @GetMapping("/booking/{bookingId:[0-9]+}")
    public ResponseEntity<ApiResponse<PaymentHistoryResponse>> history(@PathVariable("bookingId") Long bookingId,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size,
            @RequestParam(name = "sort", defaultValue = "id,desc") String sort) {
        return ResponseEntity.ok(
                ApiResponse.success("Lấy lịch sử thanh toán thành công", service.history(bookingId, page, size, sort)));
    }
}
