package vn.staynest.feature.booking;

import vn.staynest.feature.booking.read.BookingListQuery;
import vn.staynest.feature.booking.read.BookingReadRepository;

import java.time.Clock;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import vn.staynest.exception.ResourceConflictException;
import vn.staynest.feature.booking.dto.BookingResponse;

@Service
public class BookingReadTransactions {
    public record DetailRead(BookingResponse response, Long overdueId) {
    }

    private final BookingReadAccess access;
    private final BookingReadRepository queries;
    private final BookingRepository bookings;
    private final BookingDetailRepository details;
    private final BookingPolicySnapshotRepository policies;
    private final BookingExpiration expiration;
    private final EntityManager em;
    private final Clock clock;

    public BookingReadTransactions(BookingReadAccess access, BookingReadRepository queries, BookingRepository bookings,
            BookingDetailRepository details, BookingPolicySnapshotRepository policies, BookingExpiration expiration,
            EntityManager em, Clock clock) {
        this.access = access;
        this.queries = queries;
        this.bookings = bookings;
        this.details = details;
        this.policies = policies;
        this.expiration = expiration;
        this.em = em;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true, isolation = Isolation.REPEATABLE_READ, timeout = 10)
    public BookingReadRepository.PageRead page(BookingListQuery query) {
        var actor = access.actor(false);
        access.listScope(actor, query);
        return queries.page(actor, query, clock.instant(), clock);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true, isolation = Isolation.REPEATABLE_READ, timeout = 10)
    public DetailRead detail(Long id) {
        var actor = access.actor(false);
        var root = queries.visible(actor, id).orElseThrow(access::notFound);
        em.refresh(root);
        if (root.getStatus() == Booking.BookingStatus.PENDING && !clock.instant().isBefore(root.getExpiresAt())) {
            return new DetailRead(null, id);
        }
        var response = BookingResponse.from(root, details.findAllByBooking_IdOrderByStayDateAsc(id),
                policies.findByBooking_Id(id)
                        .orElseThrow(() -> new ResourceConflictException("Đơn thiếu snapshot")));
        return new DetailRead(response, null);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED, timeout = 15)
    public void expireScoped(Long id) {
        var actor = access.actor(true);
        var candidate = queries.visible(actor, id).orElseThrow(access::notFound);
        Long userId = candidate.getUser().getId();
        Long propertyId = candidate.getProperty().getId();
        access.lockOperationalOwner(actor, candidate);
        var root = bookings.findLockedById(id).orElseThrow(access::notFound);
        em.refresh(root);
        if (!userId.equals(root.getUser().getId()) || !propertyId.equals(root.getProperty().getId())) {
            throw new ResourceConflictException("Quan hệ đơn đã thay đổi trong lúc chờ");
        }
        expiration.expireLocked(root, details.findAllByBooking_IdOrderByStayDateAsc(id));
    }
}
