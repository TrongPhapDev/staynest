package vn.staynest.feature.booking;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import jakarta.persistence.EntityManager;
import org.springframework.dao.DataAccessException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.annotation.*;
import vn.staynest.exception.*;
import vn.staynest.feature.booking.dto.*;
import vn.staynest.feature.payment.*;
import vn.staynest.feature.user.User;

@Service
@PreAuthorize("hasAnyRole('GUEST','PARTNER','ADMIN')")
@Transactional(propagation = Propagation.NOT_SUPPORTED)
public class BookingCancellationService {
    private final BookingCancellationTransactions transactions;

    public BookingCancellationService(BookingCancellationTransactions transactions) {
        this.transactions = transactions;
    }

    public BookingCancellationResponse cancel(Long id, CancelBookingRequest request) {
        if (id == null || id <= 0 || request == null || request.reason() == null || request.reason().isBlank()
                || request.reason().length() > 255) {
            throw new InvalidRequestException("ID phải dương; lý do hủy bắt buộc, tối đa 255 ký tự");
        }
        BookingCancellationResponse response;
        try {
            response = transactions.cancel(id, request.reason().trim());
        } catch (DataAccessException | TransactionException | jakarta.persistence.PessimisticLockException
                | jakarta.persistence.LockTimeoutException | jakarta.persistence.OptimisticLockException ex) {
            throw new ResourceConflictException("Chưa thể hủy đơn, vui lòng thử lại", ex);
        }

        if (Booking.BookingStatus.EXPIRED.name().equals(response.booking().status())) {
            throw new ResourceConflictException("Đơn đã hết hạn; tồn kho đã được hoàn, không thể hủy");
        }
        return response;
    }
}

@Service
class BookingCancellationTransactions {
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

final class BookingRefundCalculator {
    private BookingRefundCalculator() {
    }

    public static BigDecimal calculate(BookingPolicySnapshot policy, BigDecimal amount, Instant now) {
        if (policy == null || amount == null || now == null || amount.signum() < 0
                || amount.stripTrailingZeros().scale() > 0 || policy.getFreeCancelBeforeHours() < 0
                || policy.getPenaltyPercent() == null || policy.getPenaltyPercent().signum() < 0
                || policy.getPenaltyPercent().compareTo(new BigDecimal("100")) > 0
                || policy.getPenaltyPercent().stripTrailingZeros().scale() > 2
                || (policy.getFreeCancelBeforeHours() > 0 && policy.getFreeCancelDeadlineAt() == null)) {
            throw new ResourceConflictException("Snapshot/giá trị hoàn tiền không nhất quán");
        }
        if (!policy.isRefundable()) {
            return BigDecimal.ZERO;
        }
        if (policy.getFreeCancelBeforeHours() > 0 && now.isBefore(policy.getFreeCancelDeadlineAt())) {
            return amount.setScale(0);
        }
        return amount.multiply(new BigDecimal("100").subtract(policy.getPenaltyPercent()))
                .divide(new BigDecimal("100"), 0, RoundingMode.HALF_UP).max(BigDecimal.ZERO).min(amount);
    }
}
