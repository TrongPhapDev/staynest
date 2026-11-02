package vn.staynest.feature.payment;

import java.math.BigDecimal;
import vn.staynest.exception.InvalidRequestException;

public record VerifiedPaymentResult(String requestRef, Payment.PaymentMethod gateway, BigDecimal amount,
        String currency, Outcome outcome, String transactionRef) {
    public enum Outcome {
        SUCCESS, FAILED
    }

    public VerifiedPaymentResult {
        if (!ascii(requestRef, 64) || gateway == null || amount == null || amount.signum() <= 0
                || amount.stripTrailingZeros().scale() > 0 || amount.precision() - amount.scale() > 15
                || !"VND".equals(currency) || outcome == null
                || (transactionRef != null && !ascii(transactionRef, 255))
                || (outcome == Outcome.SUCCESS && transactionRef == null)) {
            throw new InvalidRequestException("Kết quả thanh toán đã xác minh không hợp lệ");
        }
    }

    private static boolean ascii(String value, int max) {
        return value != null && !value.isEmpty() && value.length() <= max
                && value.chars().allMatch(c -> c >= 33 && c <= 126);
    }
}
