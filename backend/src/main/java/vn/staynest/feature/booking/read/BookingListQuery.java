package vn.staynest.feature.booking.read;

import vn.staynest.feature.booking.*;

import vn.staynest.exception.InvalidRequestException;

public record BookingListQuery(View view, Long propertyId, Booking.BookingStatus status, int page, int size,
        String sort) {
    public enum View {
        MY, PROPERTY, ADMIN
    }

    public BookingListQuery {
        if (view == null || page < 0 || size < 1 || size > 50 || (long) page * size > Integer.MAX_VALUE
                || !"createdAt,desc".equals(sort) || (propertyId != null && propertyId <= 0)
                || (view == View.PROPERTY && propertyId == null)) {
            throw new InvalidRequestException("Phân trang không hợp lệ; sort chỉ hỗ trợ createdAt,desc");
        }
    }
}
