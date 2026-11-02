package vn.staynest.feature.booking;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import vn.staynest.exception.ResourceConflictException;

public final class BookingRefundCalculator {
    private BookingRefundCalculator() {
    }

    public static BigDecimal calculate(BookingPolicySnapshot policy, BigDecimal amount, Instant now) {
        if (policy == null || amount == null || now == null || amount.signum() < 0
                || amount.stripTrailingZeros().scale() > 0 || policy.getFreeCancelBeforeHours() < 0
                || policy.getPenaltyPercent() == null || policy.getPenaltyPercent().signum() < 0
                || policy.getPenaltyPercent().compareTo(new BigDecimal("100")) > 0
                || policy.getPenaltyPercent().stripTrailingZeros().scale() > 2
                || (policy.getFreeCancelBeforeHours() > 0 && policy.getFreeCancelDeadlineAt() == null)) {
            throw new ResourceConflictException("Snapshot/giá trị hoàn tiền không nhất quán");
        }
        if (!policy.isRefundable()) {
            return BigDecimal.ZERO;
        }
        if (policy.getFreeCancelBeforeHours() > 0 && now.isBefore(policy.getFreeCancelDeadlineAt())) {
            return amount.setScale(0);
        }
        return amount.multiply(new BigDecimal("100").subtract(policy.getPenaltyPercent()))
                .divide(new BigDecimal("100"), 0, RoundingMode.HALF_UP).max(BigDecimal.ZERO).min(amount);
    }
}
