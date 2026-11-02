package vn.staynest.feature.payment;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.stereotype.Component;
import vn.staynest.exception.*;
import vn.staynest.feature.booking.Booking;

@Component
public class PaymentAttemptFactory {
    public Payment create(Booking booking, PaymentAttemptCommand command, Instant now) {
        if (booking == null || command == null || now == null || booking.getId() == null
                || !booking.getId().equals(command.bookingId())) {
            throw new InvalidRequestException("Quan hệ Booking của payment không hợp lệ");
        }
        if (booking.getStatus() != Booking.BookingStatus.PENDING || booking.getExpiresAt() == null
                || !now.isBefore(booking.getExpiresAt())) {
            throw new ResourceConflictException("Booking phải PENDING và còn hạn để tạo payment attempt");
        }
        var amount = booking.getTotalPrice();
        if (!"VND".equals(booking.getCurrency()) || amount == null || amount.signum() <= 0
                || amount.stripTrailingZeros().scale() > 0
                || amount.compareTo(new BigDecimal("999999999999999")) > 0) {
            throw new InvalidRequestException(
                    "Payment phải có số tiền VND nguyên đồng dương trong giới hạn DECIMAL(15,0)");
        }
        return Payment.pending(booking, command, amount.setScale(0), now.truncatedTo(ChronoUnit.MICROS));
    }
}
