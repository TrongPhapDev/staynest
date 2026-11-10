package vn.staynest.feature.review;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.*;

import java.util.Optional;

public interface ReviewRepository
        extends JpaRepository<Review, Long>, JpaSpecificationExecutor<Review> {
    boolean existsByBooking_Id(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Review> findLockedById(Long id);
}
