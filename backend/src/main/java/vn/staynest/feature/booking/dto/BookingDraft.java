package vn.staynest.feature.booking.dto;

import java.util.List;
import vn.staynest.feature.booking.Booking;
import vn.staynest.feature.booking.BookingDetail;
import vn.staynest.feature.booking.BookingPolicySnapshot;

public record BookingDraft(Booking booking, List<BookingDetail> details, BookingPolicySnapshot policySnapshot) {
    public BookingDraft {
        details = List.copyOf(details);
    }
}

