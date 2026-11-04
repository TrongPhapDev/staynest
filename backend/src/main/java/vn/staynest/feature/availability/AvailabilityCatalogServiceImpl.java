package vn.staynest.feature.availability;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.staynest.exception.*;
import vn.staynest.feature.partner.Partner;
import vn.staynest.feature.property.Property;
import vn.staynest.feature.roomtype.*;
import vn.staynest.feature.availability.dto.AvailabilityPublicResponse;

@Service
@Transactional(readOnly = true)
public class AvailabilityCatalogServiceImpl implements AvailabilityCatalogService {
    private final RoomAvailabilityRepository inventory;
    private final RoomTypeRepository rooms;
    private final Clock clock;

    public AvailabilityCatalogServiceImpl(RoomAvailabilityRepository inventory, RoomTypeRepository rooms, Clock clock) {
        this.inventory = inventory;
        this.rooms = rooms;
        this.clock = clock;
    }

    @Override
    public List<AvailabilityPublicResponse> list(Long roomTypeId, LocalDate from, LocalDate to) {
        LocalDate today = LocalDate.now(clock.withZone(ZoneId.of("Asia/Ho_Chi_Minh")));
        if (roomTypeId == null || roomTypeId <= 0 || from == null || to == null || !to.isAfter(from)
                || from.isBefore(today) || ChronoUnit.DAYS.between(from, to) > 90) {
            throw new InvalidRequestException("roomTypeId phải dương; khoảng [from,to) từ hôm nay, dài 1–90 ngày");
        }
        RoomType room = rooms.findByIdAndStatusAndProperty_StatusAndProperty_Partner_Status(roomTypeId,
                RoomType.RoomStatus.ACTIVE, Property.PropertyStatus.ACTIVE, Partner.PartnerStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy loại phòng"));
        return inventory
                .findAllByRoomType_IdAndStayDateGreaterThanEqualAndStayDateLessThanAndRoomType_StatusAndRoomType_Property_StatusAndRoomType_Property_Partner_StatusOrderByStayDateAsc(
                        roomTypeId, from, to, RoomType.RoomStatus.ACTIVE, Property.PropertyStatus.ACTIVE,
                        Partner.PartnerStatus.ACTIVE)
                .stream().map(row -> AvailabilityPublicResponse.fromEntity(row, room.getBasePrice())).toList();
    }
}
