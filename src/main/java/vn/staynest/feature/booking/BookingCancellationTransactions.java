package vn.staynest.feature.booking;

import java.math.BigDecimal;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import vn.staynest.exception.ResourceConflictException;
import vn.staynest.feature.booking.dto.*;
import vn.staynest.feature.user.User;
import vn.staynest.feature.payment.*;

@Service
public class BookingCancellationTransactions {
    private final BookingReadAccess access;
    private final BookingRepository bookings;
    private final BookingDetailRepository details;
    private final BookingPolicySnapshotRepository policies;
    private final BookingExpiration expiration;
    private final EntityManager em;
    private final PaymentRepository payments;

    public BookingCancellationTransactions(BookingReadAccess access, BookingRepository bookings,
            BookingDetailRepository details, BookingPolicySnapshotRepository policies, BookingExpiration expiration,
            EntityManager em, PaymentRepository payments) {
        this.access = access;
        this.bookings = bookings;
        this.details = details;
        this.policies = policies;
        this.expiration = expiration;
        this.em = em;
        this.payments = payments;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED, timeout = 15)
    public BookingCancellationResponse cancel(Long id, String reason) {
        var actor = access.actor(true);
                                                                              
        var candidate = bookings.findById(id).orElseThrow(access::notFound);
        if (actor.getRole() != User.UserRole.ADMIN && !actor.getId().equals(candidate.getUser().getId())) {
            throw access.notFound();
        }
        var root = bookings.findLockedById(id).orElseThrow(access::notFound);
        em.refresh(root);
        if (actor.getRole() != User.UserRole.ADMIN && !actor.getId().equals(root.getUser().getId())) {
            throw access.notFound();
        }
        var state = root.getStatus();
        if (state != Booking.BookingStatus.PENDING && state != Booking.BookingStatus.CONFIRMED
                && state != Booking.BookingStatus.CANCELLED && state != Booking.BookingStatus.EXPIRED) {
            throw new ResourceConflictException("Không thể hủy đơn ở trạng thái hiện tại");
        }
        Payment accepted = null;
        if (state == Booking.BookingStatus.CONFIRMED || state == Booking.BookingStatus.CANCELLED) {
            var attempts = payments.findAllLockedByBooking_IdOrderByIdAsc(id);
            attempts.forEach(em::refresh);
            if (root.getConfirmedPaymentId() != null) {
                accepted = attempts.stream().filter(p -> p.getId().equals(root.getConfirmedPaymentId())).findFirst()
                        .orElseThrow(() -> new ResourceConflictException("Đơn thiếu accepted payment"));
                if (accepted.getAmount().compareTo(root.getTotalPrice()) != 0
                        || !accepted.getCurrency().equals(root.getCurrency())
                        || accepted.getPaidAt() == null || accepted.getTransactionRef() == null) {
                    throw new ResourceConflictException("Accepted payment không nhất quán");
                }
            } else if (state == Booking.BookingStatus.CONFIRMED && root.getTotalPrice().signum() != 0) {
                throw new ResourceConflictException("Đơn đã xác nhận thiếu accepted payment");
            }
        }
        var lines = details.findAllByBooking_IdOrderByStayDateAsc(id);
        var policy = policies.findByBooking_Id(id)
                .orElseThrow(() -> new ResourceConflictException("Đơn thiếu snapshot"));
        if (state == Booking.BookingStatus.PENDING) {
            expiration.cancelPendingLocked(root, lines, reason);
        }
        if (state == Booking.BookingStatus.CONFIRMED) {
            if (accepted != null && accepted.getPaymentStatus() != Payment.PaymentStatus.SUCCESS) {
                throw new ResourceConflictException("Accepted payment không ở SUCCESS");
            }
            expiration.cancelConfirmedLocked(root, lines, reason);
            var refund = BookingRefundCalculator.calculate(policy, root.getTotalPrice(), root.getCancelledAt());
            if (accepted != null) {
                accepted.requestCancellationRefund(refund);
                payments.flush();
            }
        }
        return new BookingCancellationResponse(BookingResponse.from(root, lines, policy),
                accepted == null ? null : accepted.getPaymentStatus().name(),
                accepted == null ? BigDecimal.ZERO : accepted.getRefundAmount(),
                root.getCurrency(), root.getCancelledAt(), root.getCancelReason());
    }
}
