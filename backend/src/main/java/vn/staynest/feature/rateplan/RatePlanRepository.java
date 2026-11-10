package vn.staynest.feature.rateplan;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.EntityGraph;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import vn.staynest.feature.roomtype.RoomType;
import vn.staynest.feature.property.Property;
import vn.staynest.feature.partneraccount.Partner;
import vn.staynest.feature.cancellationpolicy.CancellationPolicy;

public interface RatePlanRepository extends JpaRepository<RatePlan, Long> {
        Page<RatePlan> findAllByRoomType_Id(Long roomTypeId, Pageable pageable);

        @Lock(LockModeType.PESSIMISTIC_WRITE)
        Optional<RatePlan> findLockedById(Long id);

        @EntityGraph(attributePaths = { "roomType", "cancellationPolicy" })
        Page<RatePlan> findAllByRoomType_IdAndStatusAndRoomType_StatusAndRoomType_Property_StatusAndRoomType_Property_Partner_StatusAndCancellationPolicy_Status(
                        Long roomTypeId, RatePlan.RateStatus status, RoomType.RoomStatus roomStatus,
                        Property.PropertyStatus propertyStatus,
                        Partner.PartnerStatus partnerStatus, CancellationPolicy.PolicyStatus policyStatus,
                        Pageable pageable);

        @EntityGraph(attributePaths = { "roomType", "cancellationPolicy" })
        Optional<RatePlan> findByIdAndStatusAndRoomType_StatusAndRoomType_Property_StatusAndRoomType_Property_Partner_StatusAndCancellationPolicy_Status(
                        Long id, RatePlan.RateStatus status, RoomType.RoomStatus roomStatus,
                        Property.PropertyStatus propertyStatus,
                        Partner.PartnerStatus partnerStatus, CancellationPolicy.PolicyStatus policyStatus);

        @Lock(LockModeType.PESSIMISTIC_READ)
        Optional<RatePlan> findSnapshotById(Long id);
}
