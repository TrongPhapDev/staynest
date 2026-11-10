package vn.staynest.feature.promotion;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.*;

import java.util.Optional;

public interface PromotionRepository extends JpaRepository<Promotion, Long> {
    Optional<Promotion> findByCode(String code);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Promotion> findLockedByCode(String code);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Promotion> findLockedById(Long id);
}
