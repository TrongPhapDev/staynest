package vn.staynest.feature.payment.dto;

import vn.staynest.feature.payment.gateway.PaymentGateway;

import java.math.BigDecimal;
import java.time.Instant;
import vn.staynest.feature.payment.*;
import vn.staynest.feature.booking.Booking;

public record PaymentInitiationResponse(Long paymentId, Long bookingId, String requestRef, BigDecimal amount,
        String currency,
        Payment.PaymentStatus paymentStatus, String paymentUrl, Instant bookingExpiresAt) {
    public static PaymentInitiationResponse from(Payment payment, Booking root) {
        return new PaymentInitiationResponse(payment.getId(), root.getId(), payment.getRequestRef(),
                payment.getAmount(), payment.getCurrency(),
                payment.getPaymentStatus(), payment.getPaymentUrl(), root.getExpiresAt());
    }

    public PaymentGateway.Request gatewayRequest() {
        return new PaymentGateway.Request(paymentId, bookingId, requestRef, amount, currency, bookingExpiresAt);
    }

    public PaymentInitiationResponse uncertain() {
        return new PaymentInitiationResponse(paymentId, bookingId, requestRef, amount, currency, paymentStatus, null,
                bookingExpiresAt);
    }
}
