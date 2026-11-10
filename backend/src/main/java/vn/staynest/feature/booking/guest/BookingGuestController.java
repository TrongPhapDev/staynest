package vn.staynest.feature.booking.guest;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.staynest.dto.ApiResponse;
import vn.staynest.dto.ResultPageDTO;
import vn.staynest.feature.booking.Booking;
import vn.staynest.feature.booking.BookingCancellationService;
import vn.staynest.feature.booking.BookingService;
import vn.staynest.feature.booking.dto.BookingCancellationResponse;
import vn.staynest.feature.booking.dto.BookingResponse;
import vn.staynest.feature.booking.dto.BookingSummaryResponse;
import vn.staynest.feature.booking.dto.CancelBookingRequest;
import vn.staynest.feature.booking.dto.CreateBookingRequest;
import vn.staynest.feature.booking.read.BookingReadService;
import vn.staynest.security.ApiPaths;

@RestController
@RequestMapping(ApiPaths.GUEST + "/bookings")
public class BookingGuestController {
    private final BookingService bookingService;
    private final BookingCancellationService cancellationService;
    private final BookingReadService readService;

    public BookingGuestController(BookingService bookingService,
                                  BookingCancellationService cancellationService,
                                  BookingReadService readService) {
        this.bookingService = bookingService;
        this.cancellationService = cancellationService;
        this.readService = readService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<BookingResponse>> create(@RequestBody CreateBookingRequest request,
            @RequestHeader("Idempotency-Key") String key) {
        var result = bookingService.create(request, key);
        return result.created()
                ? ResponseEntity.status(HttpStatus.CREATED)
                        .body(ApiResponse.created("Đặt phòng thành công", result.booking()))
                : ResponseEntity.ok(ApiResponse.success("Yêu cầu đặt phòng đã được xử lý", result.booking()));
    }

    @GetMapping("/my")
    public ResponseEntity<ApiResponse<ResultPageDTO<BookingSummaryResponse>>> my(
            @RequestParam(name = "status", required = false) Booking.BookingStatus status,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size,
            @RequestParam(name = "sort", defaultValue = "createdAt,desc") String sort) {
        return ResponseEntity
                .ok(ApiResponse.success("Lấy đơn của tôi thành công", readService.my(status, page, size, sort)));
    }

    @GetMapping("/{id:[0-9]+}")
    public ResponseEntity<ApiResponse<BookingResponse>> detail(@PathVariable("id") Long id) {
        return ResponseEntity.ok(ApiResponse.success("Lấy chi tiết đơn thành công", readService.detail(id)));
    }

    @PostMapping("/{id:[0-9]+}/cancel")
    public ResponseEntity<ApiResponse<BookingCancellationResponse>> cancel(@PathVariable("id") Long id,
            @Valid @RequestBody CancelBookingRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Hủy đơn thành công", cancellationService.cancel(id, request)));
    }
}
