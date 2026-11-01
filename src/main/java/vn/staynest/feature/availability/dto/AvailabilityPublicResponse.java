package vn.staynest.feature.availability.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import vn.staynest.feature.availability.RoomAvailability;

                                                                                    
public record AvailabilityPublicResponse(Long roomTypeId, LocalDate stayDate, int roomsAvailable,
        BigDecimal effectiveBasePrice, String currency) {
    public static AvailabilityPublicResponse fromEntity(RoomAvailability row, BigDecimal roomBasePrice) {
        return new AvailabilityPublicResponse(row.getRoomType().getId(), row.getStayDate(), row.getRoomsAvailable(),
                row.getPriceOverride() == null ? roomBasePrice : row.getPriceOverride(), "VND");
    }
}
