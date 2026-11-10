package vn.staynest.feature.booking;

import java.time.Clock;
import java.util.List;
import jakarta.persistence.EntityManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
@Transactional(propagation = Propagation.NOT_SUPPORTED)
public class BookingExpiryWorker {
    private static final Logger log = LoggerFactory.getLogger(BookingExpiryWorker.class);

    public record BatchResult(int scanned, int expired, int failed) {
    }

    private final BookingExpiryTransactions transactions;

    public BookingExpiryWorker(BookingExpiryTransactions transactions) {
        this.transactions = transactions;
    }

    public BatchResult runBatch(int limit) {
        if (limit < 1 || limit > 200) {
            throw new IllegalArgumentException("Expiry batch must be 1..200");
        }
        var ids = transactions.candidates(limit);
        int expired = 0, failed = 0;
        for (Long id : ids) {
            try {
                if (transactions.expire(id)) {
                    expired++;
                }
            } catch (RuntimeException ex) {
                failed++;
                log.error("Booking expiry failed for booking {}; next tick will retry", id, ex);
            }
        }
        return new BatchResult(ids.size(), expired, failed);
    }
}

@Service
class BookingExpiryTransactions {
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
