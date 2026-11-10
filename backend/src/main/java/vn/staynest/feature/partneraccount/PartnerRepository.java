package vn.staynest.feature.partneraccount;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import jakarta.persistence.LockModeType;

public interface PartnerRepository extends JpaRepository<Partner, Long> {
    boolean existsByUserId(Long userId);

    Optional<Partner> findByUserId(Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Partner> findLockedById(Long id);

    Page<Partner> findAllByStatus(Partner.PartnerStatus status, Pageable gPageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Partner> findLockedByUserId(Long userId);

    @Lock(LockModeType.PESSIMISTIC_READ)
    Optional<Partner> findSnapshotById(Long id);
}
