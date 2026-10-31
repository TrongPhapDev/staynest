package vn.staynest.feature.property.dto;

import java.math.BigDecimal;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.*;
import vn.staynest.feature.property.Property;

   
                                                                               
                  
   
public record UpdatePropertyRequest(
        @NotBlank @Size(max = 255) String name,
        @NotNull Property.PropertyType propertyType,
        @Min(1) @Max(5) Byte starRating,
        @NotBlank @Size(max = 100) String city,
        @NotBlank @Size(max = 500) String address,
        @DecimalMin("-90") @DecimalMax("90") @Digits(integer = 3, fraction = 7) BigDecimal latitude,
        @DecimalMin("-180") @DecimalMax("180") @Digits(integer = 3, fraction = 7) BigDecimal longitude,
        @Size(max = 10000) String description) {
    @JsonIgnore
    @AssertTrue(message = "Cần gửi cả latitude và longitude hoặc cùng bỏ trống")
    public boolean isCoordinatesComplete() {
        return (latitude == null) == (longitude == null);
    }
}
