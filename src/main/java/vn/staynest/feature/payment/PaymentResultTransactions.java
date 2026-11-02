package vn.staynest.feature.payment;

import java.time.Clock;
import java.time.temporal.ChronoUnit;
import jakarta.persistence.EntityManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import vn.staynest.exception.*;
import vn.staynest.feature.booking.*;

@Service
public class PaymentResultTransactions {
    public enum Decision {
        CONFIRMED, REFUND_QUEUED, FAILED, REPLAY
    }

    private static final Logger log = LoggerFactory.getLogger(PaymentResultTransactions.class);
    private final BookingRepository bookings;
    private final PaymentRepository payments;
    private final BookingDetailRepository details;
    private final BookingExpiration expiration;
    private final EntityManager em;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    public PaymentResultTransactions(BookingRepository bookings, PaymentRepository payments,
            BookingDetailRepository details, BookingExpiration expiration, EntityManager em, Clock clock,
            ApplicationEventPublisher events) {
        this.bookings = bookings;
        this.payments = payments;
        this.details = details;
        this.expiration = expiration;
        this.em = em;
        this.clock = clock;
        this.events = events;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED, timeout = 15)
    public Decision apply(VerifiedPaymentResult result) {
        if (result == null) {
            throw new InvalidRequestException("Thiếu kết quả thanh toán");
        }

        var candidate = payments.findByRequestRef(result.requestRef())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy payment reference"));
        var root = bookings.findLockedById(candidate.getBooking().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy Booking của payment"));
        em.refresh(root);
        var attempts = payments.findAllLockedByBooking_IdOrderByIdAsc(root.getId());
        attempts.forEach(em::refresh);
        var payment = attempts.stream().filter(p -> p.getId().equals(candidate.getId())).findFirst()
                .orElseThrow(() -> new ResourceConflictException("Payment đã thay đổi, cần đối chiếu"));
        if (!payment.getRequestRef().equals(result.requestRef()) || payment.getPaymentMethod() != result.gateway()
                || payment.getAmount().compareTo(result.amount()) != 0
                || !payment.getCurrency().equals(result.currency())
                || root.getTotalPrice().compareTo(payment.getAmount()) != 0
                || !root.getCurrency().equals(payment.getCurrency())
                || (payment.getTransactionRef() != null && result.transactionRef() != null
                        && !payment.getTransactionRef().equals(result.transactionRef()))) {
            log.warn("Rejected conflicting verified payment result: paymentId={}, bookingId={}", payment.getId(),
                    root.getId());
            throw new ResourceConflictException("Kết quả thanh toán mâu thuẫn, cần đối chiếu");
        }
        var now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        if (root.getStatus() == Booking.BookingStatus.PENDING) {
            if (root.getExpiresAt() == null || root.getConfirmedPaymentId() != null) {
                throw new ResourceConflictException("Trạng thái Booking không nhất quán");
            }
            if (!now.isBefore(root.getExpiresAt())) {
                expiration.expireLocked(root, details.findAllByBooking_IdOrderByStayDateAsc(root.getId()));
                now = clock.instant().truncatedTo(ChronoUnit.MICROS);
            }
        }
        if (payment.hasReceivedMoney()) {
            return Decision.REPLAY;
        }
        if (result.outcome() == VerifiedPaymentResult.Outcome.FAILED) {
            boolean changed = payment.recordFailure(result.transactionRef());
            payments.flush();
            return changed ? Decision.FAILED : Decision.REPLAY;
        }

        if (root.getStatus() == Booking.BookingStatus.PENDING) {
            payment.recordMoney(result.transactionRef(), now, null);
            root.confirmPaid(payment, now);
            payments.flush();
            bookings.flush();
            events.publishEvent(new BookingPaymentConfirmed(root.getId(), payment.getId()));
            return Decision.CONFIRMED;
        }
        var reason = root.getConfirmedPaymentId() == null ? Payment.RefundReason.LATE_PAYMENT
                : Payment.RefundReason.DUPLICATE_PAYMENT;
        payment.recordMoney(result.transactionRef(), now, reason);
        payments.flush();
        return Decision.REFUND_QUEUED;
    }
}
