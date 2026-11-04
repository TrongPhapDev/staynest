package vn.staynest.feature.booking.dto;

import java.math.BigDecimal;
import java.time.Instant;

   
                                                                             
                      
   
public record BookingCancellationResponse(BookingResponse booking, String paymentStatus, BigDecimal refundAmount,
                String currency, Instant cancelledAt, String cancelReason) {
}
