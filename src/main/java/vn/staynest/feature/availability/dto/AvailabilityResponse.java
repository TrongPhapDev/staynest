package vn.staynest.feature.availability.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import vn.staynest.feature.availability.RoomAvailability;

public record AvailabilityResponse(Long id, Long roomTypeId, LocalDate stayDate, int totalRooms, int roomsAvailable,
        int reservedRooms, BigDecimal priceOverride, Long version, Instant createdAt, Instant updatedAt) {
    public static AvailabilityResponse fromEntity(RoomAvailability row) {
        return new AvailabilityResponse(row.getId(), row.getRoomType().getId(), row.getStayDate(), row.getTotalRooms(),
                row.getRoomsAvailable(), row.getTotalRooms() - row.getRoomsAvailable(), row.getPriceOverride(), row.getVersion(),
                row.getCreatedAt(), row.getUpdatedAt());
    }
}
