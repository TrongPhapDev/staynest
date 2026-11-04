package vn.staynest.feature.booking.dto;

import java.time.LocalDate;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.*;

public record CreateBookingRequest(
        @NotNull @Positive Long propertyId,
        @NotNull @Positive Long roomTypeId,
        @NotNull @Positive Long ratePlanId,
        @NotNull @Min(1) @Max(10) Integer quantity,
        @NotNull @Min(1) Integer adults,
        @Min(0) Integer children,
        @NotNull LocalDate checkInDate,
        @NotNull LocalDate checkOutDate,
        @NotBlank @Size(max = 150) String contactName,
        @NotBlank @Email @Size(max = 255) String contactEmail,
        @NotBlank @Size(max = 30) String contactPhone,
        @Size(max = 50) String promotionCode) {
    @JsonAnySetter
    public void rejectUnknown(String field, Object value) {
        throw new IllegalArgumentException("Trường không được hỗ trợ: " + field);
    }
}
