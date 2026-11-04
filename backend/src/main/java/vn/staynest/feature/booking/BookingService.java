package vn.staynest.feature.booking;

import vn.staynest.feature.booking.dto.CreateBookingRequest;

public interface BookingService {
    BookingCreateResult create(CreateBookingRequest request, String idempotencyKey);
}
