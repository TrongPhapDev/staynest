package vn.staynest.feature.availability;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import vn.staynest.feature.roomtype.RoomType;
import vn.staynest.feature.property.Property;
import vn.staynest.feature.partneraccount.Partner;

public interface RoomAvailabilityRepository extends JpaRepository<RoomAvailability, Long> {
        @Lock(LockModeType.PESSIMISTIC_WRITE)
        Optional<RoomAvailability> findLockedByRoomType_IdAndStayDate(Long roomTypeId, LocalDate stayDate);

        List<RoomAvailability> findAllByRoomType_IdAndStayDateGreaterThanEqualAndStayDateLessThanOrderByStayDateAsc(
                        Long roomTypeId, LocalDate from, LocalDate to);

        List<RoomAvailability> findAllByRoomType_IdAndStayDateGreaterThanEqualAndStayDateLessThanAndRoomType_StatusAndRoomType_Property_StatusAndRoomType_Property_Partner_StatusOrderByStayDateAsc(
                        Long roomTypeId, LocalDate from, LocalDate to, RoomType.RoomStatus roomStatus,
                        Property.PropertyStatus propertyStatus, Partner.PartnerStatus partnerStatus);
}
