package vn.staynest.feature.booking;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BookingDetailRepository extends JpaRepository<BookingDetail, Long> {
    List<BookingDetail> findAllByBooking_IdOrderByStayDateAsc(Long bookingId);
}

