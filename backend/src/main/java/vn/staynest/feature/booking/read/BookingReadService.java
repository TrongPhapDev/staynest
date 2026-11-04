package vn.staynest.feature.booking.read;

import vn.staynest.feature.booking.*;

import vn.staynest.dto.ResultPageDTO;
import vn.staynest.feature.booking.dto.*;

public interface BookingReadService {
    ResultPageDTO<BookingSummaryResponse> my(Booking.BookingStatus status, int page, int size, String sort);

    ResultPageDTO<BookingSummaryResponse> property(Long propertyId, Booking.BookingStatus status, int page, int size,
            String sort);

    ResultPageDTO<BookingSummaryResponse> all(Long propertyId, Booking.BookingStatus status, int page, int size,
            String sort);

    BookingResponse detail(Long id);
}
