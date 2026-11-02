package vn.staynest.feature.booking;

import java.util.List;

public record BookingDraft(Booking booking, List<BookingDetail> details, BookingPolicySnapshot policySnapshot) {
    public BookingDraft {
        details = List.copyOf(details);
    }
}
