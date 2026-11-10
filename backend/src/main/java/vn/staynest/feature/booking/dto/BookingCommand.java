package vn.staynest.feature.booking.dto;

import java.time.Instant;

public record BookingCommand(CreateBookingRequest request, Instant checkInAt, Instant checkOutAt,
        String idempotencyKey, String requestHash) {
}

