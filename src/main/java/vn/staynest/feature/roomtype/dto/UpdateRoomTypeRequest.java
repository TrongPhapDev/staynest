package vn.staynest.feature.roomtype.dto;

import java.math.BigDecimal;
import jakarta.validation.constraints.*;
import vn.staynest.feature.roomtype.RoomType;

                                                             
public record UpdateRoomTypeRequest(
                @NotBlank @Size(max = 150) String name,
                @Size(max = 10000) String description,
                @NotNull @Min(1) Integer maxAdults,
                @NotNull @Min(0) Integer maxChildren,
                @NotNull @DecimalMin("0") @Digits(integer = 15, fraction = 0) BigDecimal basePrice,
                @NotNull RoomType.RoomStatus status) {
}
