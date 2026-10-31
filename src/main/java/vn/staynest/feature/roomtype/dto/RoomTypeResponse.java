package vn.staynest.feature.roomtype.dto;

import java.math.BigDecimal;
import java.time.Instant;
import vn.staynest.feature.roomtype.RoomType;

public record RoomTypeResponse(Long id, Long propertyId, String name, String description,
        int maxAdults, int maxChildren, BigDecimal basePrice, String status, Instant createdAt, Instant updatedAt) {
    public static RoomTypeResponse fromEntity(RoomType room) {
        return new RoomTypeResponse(room.getId(), room.getProperty().getId(), room.getName(), room.getDescription(),
                room.getMaxAdults(), room.getMaxChildren(), room.getBasePrice(), room.getStatus().name(),
                room.getCreatedAt(), room.getUpdatedAt());
    }
}
