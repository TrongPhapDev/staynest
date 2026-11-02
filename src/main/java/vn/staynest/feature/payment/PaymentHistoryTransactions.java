package vn.staynest.feature.payment;

import vn.staynest.feature.booking.read.BookingReadRepository;

import java.time.Clock;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import vn.staynest.exception.ResourceNotFoundException;
import vn.staynest.feature.booking.*;
import vn.staynest.feature.payment.dto.PaymentHistoryResponse;

@Service
public class PaymentHistoryTransactions {
    public record Read(PaymentHistoryResponse response, Long overdueId) {
    }

    private final BookingReadAccess access;
    private final BookingReadRepository bookings;
    private final PaymentHistoryRepository history;
    private final EntityManager em;
    private final Clock clock;

    public PaymentHistoryTransactions(BookingReadAccess access, BookingReadRepository bookings,
            PaymentHistoryRepository history, EntityManager em, Clock clock) {
        this.access = access;
        this.bookings = bookings;
        this.history = history;
        this.em = em;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true, isolation = Isolation.REPEATABLE_READ, timeout = 10)
    public Read read(PaymentHistoryQuery query) {
        var actor = access.actor(false);
        var root = bookings.visible(actor, query.bookingId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy Booking trong phạm vi truy cập"));
        em.refresh(root);
        if (root.getStatus() == Booking.BookingStatus.PENDING && !clock.instant().isBefore(root.getExpiresAt())) {
            return new Read(null, root.getId());
        }
        var page = history.page(query);
                                                                                       
                                
        return new Read(new PaymentHistoryResponse(root.getId(), root.getStatus(), root.getExpiresAt(),
                root.getConfirmedPaymentId(), page), null);
    }
}
