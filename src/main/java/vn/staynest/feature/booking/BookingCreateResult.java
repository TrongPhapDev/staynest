package vn.staynest.feature.booking;

import vn.staynest.feature.booking.dto.BookingResponse;

public record BookingCreateResult(BookingResponse booking, boolean created) {
}
