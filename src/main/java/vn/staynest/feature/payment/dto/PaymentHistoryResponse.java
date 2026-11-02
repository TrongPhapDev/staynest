package vn.staynest.feature.payment.dto;

import java.math.BigDecimal;
import java.time.Instant;
import vn.staynest.dto.ResultPageDTO;
import vn.staynest.feature.booking.Booking;
import vn.staynest.feature.payment.Payment;

   
                                                                          
                                  
   
public record PaymentHistoryResponse(Long bookingId, Booking.BookingStatus bookingStatus, Instant bookingExpiresAt,
                Long acceptedPaymentId, ResultPageDTO<Attempt> attempts) {
        public record Attempt(Long paymentId, Payment.PaymentMethod paymentMethod, Payment.PaymentStatus paymentStatus,
                        BigDecimal amount, String currency, Instant paidAt, BigDecimal refundAmount,
                        Payment.RefundReason refundReason,
                        Instant refundedAt, Instant createdAt, Instant updatedAt) {
        }
}
