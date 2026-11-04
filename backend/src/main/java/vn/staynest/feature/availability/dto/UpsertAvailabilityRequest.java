package vn.staynest.feature.availability.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.*;

public record UpsertAvailabilityRequest(
        @NotNull @Positive Long roomTypeId,
        @NotNull LocalDate stayDate,
        @NotNull @Min(0) Integer totalRooms,
        @DecimalMin("0") @Digits(integer = 15, fraction = 0) BigDecimal priceOverride,
        @PositiveOrZero Long expectedVersion) {
    @JsonAnySetter
    public void rejectUnknown(String field, Object value) {
        throw new IllegalArgumentException("Trường không được hỗ trợ: " + field);
    }
}
