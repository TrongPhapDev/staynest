package vn.staynest.feature.payment.dto;

import java.math.BigDecimal;
import java.time.Instant;
import vn.staynest.feature.payment.Payment;

public record RefundProgressResponse(Long paymentId, Long bookingId, Payment.PaymentStatus paymentStatus,
        BigDecimal refundAmount, String currency, Instant refundedAt) {
    public static RefundProgressResponse from(Payment payment) {
        return new RefundProgressResponse(payment.getId(), payment.getBooking().getId(), payment.getPaymentStatus(),
                payment.getRefundAmount(), payment.getCurrency(), payment.getRefundedAt());
    }
}
