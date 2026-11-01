package vn.staynest.feature.cancellationpolicy;

import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface CancellationPolicyRepository extends JpaRepository<CancellationPolicy, Long> {
    Page<CancellationPolicy> findAllByStatus(CancellationPolicy.PolicyStatus status, Pageable pageable);

    Optional<CancellationPolicy> findByIdAndStatus(Long id, CancellationPolicy.PolicyStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<CancellationPolicy> findLockedById(Long id);

    @Lock(LockModeType.PESSIMISTIC_READ)
    Optional<CancellationPolicy> findSnapshotById(Long id);
}
