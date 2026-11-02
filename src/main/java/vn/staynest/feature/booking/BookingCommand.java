package vn.staynest.feature.booking;

import java.time.Instant;
import vn.staynest.feature.booking.dto.CreateBookingRequest;

public record BookingCommand(CreateBookingRequest request, Instant checkInAt, Instant checkOutAt,
        String idempotencyKey, String requestHash) {
}
