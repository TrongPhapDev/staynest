package vn.staynest.feature.booking.web;

import vn.staynest.feature.booking.*;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.staynest.dto.ApiResponse;
import vn.staynest.feature.booking.dto.*;

@RestController
@RequestMapping("/api/v1/bookings")
public class BookingCancellationController {
    private final BookingCancellationService service;

    public BookingCancellationController(BookingCancellationService service) {
        this.service = service;
    }

    @PostMapping("/{id:[0-9]+}/cancel")
    public ResponseEntity<ApiResponse<BookingCancellationResponse>> cancel(@PathVariable("id") Long id,
            @Valid @RequestBody CancelBookingRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Hủy đơn thành công", service.cancel(id, request)));
    }
}
