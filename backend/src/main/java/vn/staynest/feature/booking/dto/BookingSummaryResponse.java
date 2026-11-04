package vn.staynest.feature.booking.dto;

import java.math.BigDecimal;
import java.time.*;

   
                                                                             
                    
   
public record BookingSummaryResponse(Long id, Long propertyId, LocalDate checkInDate, LocalDate checkOutDate,
                int adults, int children, BigDecimal totalPrice, String currency, String status, Instant expiresAt,
                Instant createdAt) {
}
