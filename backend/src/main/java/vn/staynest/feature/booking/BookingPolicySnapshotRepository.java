package vn.staynest.feature.booking;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BookingPolicySnapshotRepository extends JpaRepository<BookingPolicySnapshot, Long> {
    Optional<BookingPolicySnapshot> findByBooking_Id(Long bookingId);
}

