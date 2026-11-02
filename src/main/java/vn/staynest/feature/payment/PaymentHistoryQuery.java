package vn.staynest.feature.payment;

import vn.staynest.exception.InvalidRequestException;

public record PaymentHistoryQuery(Long bookingId, int page, int size, String sort) {
    public PaymentHistoryQuery {
        if (bookingId == null || bookingId <= 0 || page < 0 || size < 1 || size > 50
                || (long) page * size > Integer.MAX_VALUE || !"id,desc".equals(sort)) {
            throw new InvalidRequestException(
                    "Booking ID phải dương; page >=0, size 1–50, offset hợp lệ và sort=id,desc");
        }
    }
}
