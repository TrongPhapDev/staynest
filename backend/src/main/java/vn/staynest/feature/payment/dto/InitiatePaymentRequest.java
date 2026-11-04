package vn.staynest.feature.payment.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.*;
import vn.staynest.feature.payment.Payment;

public record InitiatePaymentRequest(@NotNull @Positive Long bookingId,@NotNull Payment.PaymentMethod paymentMethod) {
    @JsonAnySetter public void rejectUnknown(String field,Object value) {
        throw new IllegalArgumentException("Trường không được hỗ trợ: "+field);
    }
}
