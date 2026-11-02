package vn.staynest.feature.booking.web;

import vn.staynest.feature.booking.*;

import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import vn.staynest.dto.ApiResponse;
import vn.staynest.feature.booking.dto.*;

@RestController
@RequestMapping("/api/v1/bookings")
public class BookingController {
    private final BookingService service;

    public BookingController(BookingService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<BookingResponse>> create(@RequestBody CreateBookingRequest request,
            @RequestHeader("Idempotency-Key") String key) {
        var result = service.create(request, key);
        return result.created()
                ? ResponseEntity.status(HttpStatus.CREATED)
                        .body(ApiResponse.created("Đặt phòng thành công", result.booking()))
                : ResponseEntity.ok(ApiResponse.success("Yêu cầu đặt phòng đã được xử lý", result.booking()));
    }
}
