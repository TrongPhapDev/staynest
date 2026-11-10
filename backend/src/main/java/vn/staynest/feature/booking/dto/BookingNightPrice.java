package vn.staynest.feature.booking.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

public record BookingNightPrice(LocalDate stayDate, BigDecimal pricePerNight) {
    public BookingNightPrice {
        Objects.requireNonNull(stayDate);
        pricePerNight = money(pricePerNight);
    }

    public static BigDecimal money(BigDecimal amount) {
        if (amount == null || amount.signum() < 0 || amount.stripTrailingZeros().scale() > 0
                || amount.compareTo(new BigDecimal("999999999999999")) > 0) {
            throw new vn.staynest.exception.InvalidRequestException(
                    "Giá trị tiền phải là VND nguyên đồng trong giới hạn DECIMAL(15,0)");
        }
        return amount.setScale(0);
    }
}

