package vn.staynest.feature.booking.admin;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.staynest.dto.ApiResponse;
import vn.staynest.dto.ResultPageDTO;
import vn.staynest.exception.InvalidRequestException;
import vn.staynest.feature.booking.Booking;
import vn.staynest.feature.booking.BookingCancellationService;
import vn.staynest.feature.booking.BookingStayService;
import vn.staynest.feature.booking.dto.BookingCancellationResponse;
import vn.staynest.feature.booking.dto.BookingResponse;
import vn.staynest.feature.booking.dto.BookingStayResponse;
import vn.staynest.feature.booking.dto.BookingSummaryResponse;
import vn.staynest.feature.booking.dto.CancelBookingRequest;
import vn.staynest.feature.booking.read.BookingReadService;
import vn.staynest.security.ApiPaths;

@RestController
@RequestMapping(ApiPaths.ADMIN + "/bookings")
public class BookingAdminController {
    private final BookingReadService readService;
    private final BookingCancellationService cancellationService;
    private final BookingStayService stayService;

    public BookingAdminController(BookingReadService readService,
                                  BookingCancellationService cancellationService,
                                  BookingStayService stayService) {
        this.readService = readService;
        this.cancellationService = cancellationService;
        this.stayService = stayService;
    }

    @GetMapping("/property/{propertyId:[0-9]+}")
    public ResponseEntity<ApiResponse<ResultPageDTO<BookingSummaryResponse>>> property(
            @PathVariable("propertyId") Long propertyId,
            @RequestParam(name = "status", required = false) Booking.BookingStatus status,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size,
            @RequestParam(name = "sort", defaultValue = "createdAt,desc") String sort) {
        return ResponseEntity.ok(ApiResponse.success("Lấy đơn của cơ sở thành công",
                readService.property(propertyId, status, page, size, sort)));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<ResultPageDTO<BookingSummaryResponse>>> all(
            @RequestParam(name = "propertyId", required = false) Long propertyId,
            @RequestParam(name = "status", required = false) Booking.BookingStatus status,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size,
            @RequestParam(name = "sort", defaultValue = "createdAt,desc") String sort) {
        return ResponseEntity.ok(
                ApiResponse.success("Lấy danh sách đơn thành công", readService.all(propertyId, status, page, size, sort)));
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

    @PostMapping("/{id}/check-in")
    public ResponseEntity<ApiResponse<BookingStayResponse>> checkIn(@PathVariable Long id,
            @RequestBody(required = false) String body) {
        if (body != null && !body.isBlank()) {
            throw new InvalidRequestException("Check-in không nhận body hoặc status từ client");
        }
        return ResponseEntity.ok(ApiResponse.success("Đã check-in", stayService.checkIn(id)));
    }

    @PostMapping("/{id}/complete")
    public ResponseEntity<ApiResponse<BookingStayResponse>> complete(@PathVariable Long id,
            @RequestBody(required = false) String body) {
        if (body != null && !body.isBlank()) {
            throw new InvalidRequestException("Hoàn tất lưu trú không nhận body hoặc status từ client");
        }
        return ResponseEntity.ok(ApiResponse.success("Đã hoàn tất lưu trú", stayService.complete(id)));
    }

    @PostMapping("/{id}/no-show")
    public ResponseEntity<ApiResponse<BookingStayResponse>> noShow(@PathVariable Long id,
            @RequestBody(required = false) String body) {
        if (body != null && !body.isBlank()) {
            throw new InvalidRequestException("No-show không nhận body hoặc status từ client");
        }
        return ResponseEntity.ok(ApiResponse.success("Đã xác nhận khách không đến", stayService.noShow(id)));
    }
}

