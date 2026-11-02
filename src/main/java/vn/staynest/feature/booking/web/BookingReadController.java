package vn.staynest.feature.booking.web;

import vn.staynest.feature.booking.read.BookingReadService;

import vn.staynest.feature.booking.*;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.staynest.dto.*;
import vn.staynest.feature.booking.dto.*;

@RestController
@RequestMapping("/api/v1/bookings")
public class BookingReadController {
    private final BookingReadService service;

    public BookingReadController(BookingReadService service) {
        this.service = service;
    }

    @GetMapping("/my")
    public ResponseEntity<ApiResponse<ResultPageDTO<BookingSummaryResponse>>> my(
            @RequestParam(name = "status", required = false) Booking.BookingStatus status,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size,
            @RequestParam(name = "sort", defaultValue = "createdAt,desc") String sort) {
        return ResponseEntity
                .ok(ApiResponse.success("Lấy đơn của tôi thành công", service.my(status, page, size, sort)));
    }

    @GetMapping("/property/{propertyId:[0-9]+}")
    public ResponseEntity<ApiResponse<ResultPageDTO<BookingSummaryResponse>>> property(
            @PathVariable("propertyId") Long propertyId,
            @RequestParam(name = "status", required = false) Booking.BookingStatus status,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size,
            @RequestParam(name = "sort", defaultValue = "createdAt,desc") String sort) {
        return ResponseEntity.ok(ApiResponse.success("Lấy đơn của cơ sở thành công",
                service.property(propertyId, status, page, size, sort)));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<ResultPageDTO<BookingSummaryResponse>>> all(
            @RequestParam(name = "propertyId", required = false) Long propertyId,
            @RequestParam(name = "status", required = false) Booking.BookingStatus status,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size,
            @RequestParam(name = "sort", defaultValue = "createdAt,desc") String sort) {
        return ResponseEntity.ok(
                ApiResponse.success("Lấy danh sách đơn thành công", service.all(propertyId, status, page, size, sort)));
    }

    @GetMapping("/{id:[0-9]+}")
    public ResponseEntity<ApiResponse<BookingResponse>> detail(@PathVariable("id") Long id) {
        return ResponseEntity.ok(ApiResponse.success("Lấy chi tiết đơn thành công", service.detail(id)));
    }
}
