package vn.staynest.feature.property;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PropertyRepository extends JpaRepository<Property, Long> {
    Page<Property> findAllByPartner_Id(Long partnerId, Pageable pageable);

    Optional<Property> findByIdAndPartner_Id(Long id, Long partnerId);
}
