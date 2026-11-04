package vn.staynest.feature.booking.dto;

import java.time.Instant;
import vn.staynest.feature.booking.Booking;

   
                                                                           
                    
   
public record BookingStayResponse(Long id, Long propertyId, String status, Instant checkInAt, Instant checkOutAt) {
    public static BookingStayResponse from(Booking booking) {
        return new BookingStayResponse(booking.getId(), booking.getProperty().getId(), booking.getStatus().name(),
                booking.getCheckInAt(), booking.getCheckOutAt());
    }
}
