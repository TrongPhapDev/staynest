package vn.staynest.feature.availability.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

public record BulkAvailabilityRequest(
        @NotNull @Positive Long roomTypeId,
        @NotNull @Size(min = 1, max = 90) List<@NotNull @Valid Item> items) {
    @JsonAnySetter public void rejectUnknown(String field, Object value) {
        throw new IllegalArgumentException("Trường không được hỗ trợ: " + field);
    }
    public record Item(
            @NotNull LocalDate stayDate,
            @NotNull @Min(0) Integer totalRooms,
            @DecimalMin("0") @Digits(integer = 15, fraction = 0) BigDecimal priceOverride,
            @PositiveOrZero Long expectedVersion) {
        @JsonAnySetter public void rejectUnknown(String field, Object value) {
            throw new IllegalArgumentException("Trường không được hỗ trợ: " + field);
        }
    }
}
