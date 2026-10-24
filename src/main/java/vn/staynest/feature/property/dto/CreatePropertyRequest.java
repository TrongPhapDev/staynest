package vn.staynest.feature.property.dto;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonIgnore;

import jakarta.validation.constraints.*;
import vn.staynest.feature.property.Property;

public record CreatePropertyRequest(
        @Positive(message = "partnerId phải là số dương") Long partnerId,

        @NotBlank(message = "Tên chỗ nghỉ không được để trống") @Size(max = 255, message = "Tên chỗ nghỉ tối đa 255 ký tự") String name,

        @NotNull(message = "Loại chỗ nghỉ là bắt buộc") Property.PropertyType propertyType,

        @Min(value = 1, message = "Hạng sao từ 1 đến 5") @Max(value = 5, message = "Hạng sao từ 1 đến 5") Byte starRating,

        @NotBlank(message = "Thành phố không được để trống") @Size(max = 100, message = "Thành phố tối đa 100 ký tự") String city,

        @NotBlank(message = "Địa chỉ không được để trống") @Size(max = 500, message = "Địa chỉ tối đa 500 ký tự") String address,

        @DecimalMin(value = "-90", message = "Vĩ độ từ -90 đến 90") @DecimalMax(value = "90", message = "Vĩ độ từ -90 đến 90") @Digits(integer = 3, fraction = 7, message = "Vĩ độ tối đa 7 chữ số thập phân") BigDecimal latitude,

        @DecimalMin(value = "-180", message = "Kinh độ từ -180 đến 180") @DecimalMax(value = "180", message = "Kinh độ từ -180 đến 180") @Digits(integer = 3, fraction = 7, message = "Kinh độ tối đa 7 chữ số thập phân") BigDecimal longitude,

        @Size(max = 10000, message = "Mô tả tối đa 10000 ký tự") String description) {
    @JsonIgnore
    @AssertTrue(message = "Cần gửi cả latitude và longitude hoặc cùng bỏ trống")
    public boolean isCoordinatesComplete() {
        return (latitude == null) == (longitude == null);
    }
}
