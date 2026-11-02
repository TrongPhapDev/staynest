package vn.staynest.feature.payment;

import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    Optional<Payment> findByBooking_IdAndIdempotencyKey(Long bookingId, String idempotencyKey);

    Optional<Payment> findByRequestRef(String requestRef);

    Optional<Payment> findByActiveBookingId(Long bookingId);

    List<Payment> findAllByBooking_IdOrderByIdAsc(Long bookingId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<Payment> findAllLockedByBooking_IdOrderByIdAsc(Long bookingId);
}
