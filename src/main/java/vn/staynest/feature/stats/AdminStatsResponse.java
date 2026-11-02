package vn.staynest.feature.stats;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import vn.staynest.feature.booking.Booking;

public record AdminStatsResponse(Instant from, Instant to, Instant statusAsOf, String currency,
        Map<Booking.BookingStatus, Long> bookingCountByStatus, BigDecimal grossPaid, BigDecimal refundsPaid,
        BigDecimal netCollected) {
    public AdminStatsResponse {
        var copy = new EnumMap<Booking.BookingStatus, Long>(Booking.BookingStatus.class);
        copy.putAll(bookingCountByStatus);
        bookingCountByStatus = Collections.unmodifiableMap(copy);
    }
}
