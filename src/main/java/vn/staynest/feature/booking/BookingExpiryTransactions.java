package vn.staynest.feature.booking;

import java.time.Clock;
import java.util.List;
import jakarta.persistence.EntityManager;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
public class BookingExpiryTransactions {
    private final BookingRepository bookings;
    private final BookingDetailRepository details;
    private final BookingExpiration expiration;
    private final EntityManager em;
    private final Clock clock;

    public BookingExpiryTransactions(BookingRepository bookings, BookingDetailRepository details,
            BookingExpiration expiration, EntityManager em, Clock clock) {
        this.bookings = bookings;
        this.details = details;
        this.expiration = expiration;
        this.em = em;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true, timeout = 10)
    public List<Long> candidates(int limit) {
        return bookings.findByStatusAndExpiresAtLessThanEqualOrderByExpiresAtAscIdAsc(
                Booking.BookingStatus.PENDING, clock.instant(), PageRequest.of(0, limit)).stream()
                .map(BookingRepository.ExpiryCandidate::getId).toList();
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED, timeout = 15)
    public boolean expire(Long id) {
        var root = bookings.findLockedById(id).orElse(null);
        if (root == null) {
            return false;
        }
        em.refresh(root);
        if (root.getStatus() != Booking.BookingStatus.PENDING) {
            return false;
        }
        expiration.expireLocked(root, details.findAllByBooking_IdOrderByStayDateAsc(id));
        return root.getStatus() == Booking.BookingStatus.EXPIRED;
    }
}
