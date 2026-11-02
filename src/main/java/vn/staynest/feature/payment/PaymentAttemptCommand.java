package vn.staynest.feature.payment;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import vn.staynest.exception.InvalidRequestException;
import vn.staynest.feature.payment.dto.InitiatePaymentRequest;

public record PaymentAttemptCommand(Long bookingId, Payment.PaymentMethod paymentMethod, String idempotencyKey) {
    public PaymentAttemptCommand {
        if (bookingId == null || bookingId <= 0 || paymentMethod == null) {
            throw new InvalidRequestException("Booking ID phải dương và paymentMethod bắt buộc");
        }
        if (idempotencyKey == null || !idempotencyKey.matches("[\\x21-\\x7E]{1,64}")) {
            throw new InvalidRequestException(
                    "Idempotency-Key bắt buộc, dài 1–64 ký tự ASCII hiển thị, không có khoảng trắng");
        }
    }

    public static PaymentAttemptCommand from(InitiatePaymentRequest request, String key) {
        if (request == null) {
            throw new InvalidRequestException("Dữ liệu thanh toán bắt buộc");
        }
        return new PaymentAttemptCommand(request.bookingId(), request.paymentMethod(), key);
    }

    public String requestHash() {
        try {

            String canonical = "payment:v1\n" + bookingId + "\n" + paymentMethod.name();
            return HexFormat.of()
                    .formatHex(MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
