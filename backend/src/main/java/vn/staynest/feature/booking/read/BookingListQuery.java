package vn.staynest.feature.booking.read;

import vn.staynest.feature.booking.*;

import vn.staynest.exception.InvalidRequestException;

public record BookingListQuery(View view, Long propertyId, Booking.BookingStatus status, int page, int size,
        String sort, String keyword, java.time.LocalDate arrival, java.time.LocalDate departure) {
    public enum View {
        MY, PROPERTY, ADMIN
    }

    public BookingListQuery(View view, Long propertyId, Booking.BookingStatus status, int page, int size, String sort) {
        this(view, propertyId, status, page, size, sort, null, null, null);
    }

    public BookingListQuery {
        if (keyword != null && keyword.length() > 100) {
            throw new InvalidRequestException("Từ khóa tối đa 100 ký tự");
        }
        if (view == null || page < 0 || size < 1 || size > 50 || (long) page * size > Integer.MAX_VALUE
                || !"createdAt,desc".equals(sort) || (propertyId != null && propertyId <= 0)
                || (view == View.PROPERTY && propertyId == null)) {
            throw new InvalidRequestException("Phân trang không hợp lệ; sort chỉ hỗ trợ createdAt,desc");
        }
    }
}
