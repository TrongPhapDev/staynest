package vn.staynest.feature.roomtype.dto;

import java.math.BigDecimal;
import vn.staynest.feature.roomtype.RoomType;

public record RoomTypePublicResponse(Long id, Long propertyId, String name, String description,
        int maxAdults, int maxChildren, BigDecimal basePrice, String primaryImageUrl, boolean primaryImageAi) {
    public RoomTypePublicResponse(Long id, Long propertyId, String name, String description, int maxAdults,
            int maxChildren, BigDecimal basePrice) {
        this(id, propertyId, name, description, maxAdults, maxChildren, basePrice, null, false);
    }
    public static RoomTypePublicResponse fromEntity(RoomType room) {
        return new RoomTypePublicResponse(room.getId(), room.getProperty().getId(), room.getName(),
                room.getDescription(),
                room.getMaxAdults(), room.getMaxChildren(), room.getBasePrice(), room.getPrimaryImageUrl(), room.isPrimaryImageAi());
    }
}
