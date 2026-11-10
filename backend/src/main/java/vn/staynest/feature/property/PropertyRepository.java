package vn.staynest.feature.property;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import jakarta.persistence.LockModeType;
import vn.staynest.feature.partneraccount.Partner;

public interface PropertyRepository extends JpaRepository<Property, Long> {
    boolean existsByPrimaryImageUrl(String url);

        Page<Property> findAllByPartner_Id(Long partnerId, Pageable pageable);

        Optional<Property> findByIdAndPartner_Id(Long id, Long partnerId);

        Page<Property> findAllByStatus(Property.PropertyStatus status, Pageable pageable);

        Page<Property> findAllByStatusAndPartner_Id(Property.PropertyStatus status, Long partnerId, Pageable pageable);

        @Lock(LockModeType.PESSIMISTIC_WRITE)
        Optional<Property> findLockedById(Long id);

        Page<Property> findAllByStatusAndPartner_Status(Property.PropertyStatus status,
                        Partner.PartnerStatus partnerStatus, Pageable pageable);

        Optional<Property> findByIdAndStatusAndPartner_Status(Long id, Property.PropertyStatus status,
                        Partner.PartnerStatus partnerStatus);

        @Lock(LockModeType.PESSIMISTIC_READ)
        Optional<Property> findSnapshotById(Long id);
}
