package vn.staynest.feature.payment.guest;

import vn.staynest.feature.payment.*;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.staynest.dto.ApiResponse;
import vn.staynest.feature.payment.dto.PaymentHistoryResponse;

import vn.staynest.security.ApiPaths;

@RestController
@RequestMapping({ApiPaths.GUEST + "/payments", ApiPaths.PARTNER + "/payments", ApiPaths.ADMIN + "/payments"})
public class PaymentHistoryGuestController {
    private final PaymentHistoryService service;

    public PaymentHistoryGuestController(PaymentHistoryService service) {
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
