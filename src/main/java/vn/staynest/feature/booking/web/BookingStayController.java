package vn.staynest.feature.booking.web;

import vn.staynest.feature.booking.*;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.staynest.dto.ApiResponse;
import vn.staynest.exception.InvalidRequestException;
import vn.staynest.feature.booking.dto.BookingStayResponse;

@RestController
@RequestMapping("/api/v1/bookings")
public class BookingStayController {
    private final BookingStayService service;

    public BookingStayController(BookingStayService service) {
        this.service = service;
    }

    @PostMapping("/{id}/check-in")
    public ResponseEntity<ApiResponse<BookingStayResponse>> checkIn(@PathVariable Long id,
            @RequestBody(required = false) String body) {
        if (body != null && !body.isBlank()) {
            throw new InvalidRequestException("Check-in không nhận body hoặc status từ client");
        }
        return ResponseEntity.ok(ApiResponse.success("Đã check-in", service.checkIn(id)));
    }

    @PostMapping("/{id}/complete")
    public ResponseEntity<ApiResponse<BookingStayResponse>> complete(@PathVariable Long id,
            @RequestBody(required = false) String body) {
        if (body != null && !body.isBlank()) {
            throw new InvalidRequestException("Hoàn tất lưu trú không nhận body hoặc status từ client");
        }
        return ResponseEntity.ok(ApiResponse.success("Đã hoàn tất lưu trú", service.complete(id)));
    }

    @PostMapping("/{id}/no-show")
    public ResponseEntity<ApiResponse<BookingStayResponse>> noShow(@PathVariable Long id,
            @RequestBody(required = false) String body) {
        if (body != null && !body.isBlank()) {
            throw new InvalidRequestException("No-show không nhận body hoặc status từ client");
        }
        return ResponseEntity.ok(ApiResponse.success("Đã xác nhận khách không đến", service.noShow(id)));
    }
}
