package vn.staynest.feature.roomtype;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import vn.staynest.feature.property.Property;
import vn.staynest.feature.partneraccount.Partner;

public interface RoomTypeRepository extends JpaRepository<RoomType, Long> {
    boolean existsByPrimaryImageUrl(String url);

        Page<RoomType> findAllByProperty_Id(Long propertyId, Pageable pageable);

        @Lock(LockModeType.PESSIMISTIC_WRITE)
        Optional<RoomType> findLockedById(Long id);

        Page<RoomType> findAllByProperty_IdAndStatusAndProperty_StatusAndProperty_Partner_Status(
                        Long propertyId, RoomType.RoomStatus status, Property.PropertyStatus propertyStatus,
                        Partner.PartnerStatus partnerStatus, Pageable pageable);

        Optional<RoomType> findByIdAndStatusAndProperty_StatusAndProperty_Partner_Status(
                        Long id, RoomType.RoomStatus status, Property.PropertyStatus propertyStatus,
                        Partner.PartnerStatus partnerStatus);

        @Lock(LockModeType.PESSIMISTIC_READ)
        Optional<RoomType> findSnapshotById(Long id);
}
