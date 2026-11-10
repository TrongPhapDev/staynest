package vn.staynest.feature.booking;

import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface BookingRepository extends JpaRepository<Booking, Long> {
    boolean existsByUser_Id(Long userId);

    boolean existsByPromotion_Id(Long promotionId);

    interface ExpiryCandidate {
        Long getId();
    }

    List<ExpiryCandidate> findByStatusAndExpiresAtLessThanEqualOrderByExpiresAtAscIdAsc(
            Booking.BookingStatus status, java.time.Instant expiresAt, org.springframework.data.domain.Pageable page);

    Optional<Booking> findByUser_IdAndIdempotencyKey(Long userId, String idempotencyKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Booking> findLockedById(Long id);
}
