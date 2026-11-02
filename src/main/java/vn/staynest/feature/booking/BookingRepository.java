package vn.staynest.feature.booking;

import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface BookingRepository extends JpaRepository<Booking, Long> {
    interface ExpiryCandidate {
        Long getId();
    }

    java.util.List<ExpiryCandidate> findByStatusAndExpiresAtLessThanEqualOrderByExpiresAtAscIdAsc(
            Booking.BookingStatus status, java.time.Instant expiresAt, org.springframework.data.domain.Pageable page);

    Optional<Booking> findByUser_IdAndIdempotencyKey(Long userId, String idempotencyKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Booking> findLockedById(Long id);
}
