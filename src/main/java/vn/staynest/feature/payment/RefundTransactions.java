package vn.staynest.feature.payment;

import vn.staynest.feature.payment.gateway.RefundGateway;

import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.Set;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import vn.staynest.exception.*;
import vn.staynest.feature.booking.BookingRepository;
import vn.staynest.feature.booking.BookingReadAccess;
import vn.staynest.feature.user.User;
import org.springframework.security.access.AccessDeniedException;
import vn.staynest.feature.payment.dto.RefundProgressResponse;

@Service
public class RefundTransactions {
    public record Prepared(RefundProgressResponse response, RefundGateway.Request request) {
    }

    private final PaymentRepository payments;
    private final BookingRepository bookings;
    private final EntityManager em;
    private final Clock clock;
    private final BookingReadAccess access;
    private final RefundDispatchRepository dispatch;
    private final RefundBackoff backoff;

    public RefundTransactions(PaymentRepository payments, BookingRepository bookings, EntityManager em, Clock clock,
            BookingReadAccess access, RefundDispatchRepository dispatch, RefundBackoff backoff) {
        this.payments = payments;
        this.bookings = bookings;
        this.em = em;
        this.clock = clock;
        this.access = access;
        this.dispatch = dispatch;
        this.backoff = backoff;
    }

    private Payment lock(Long paymentId) {
        if (paymentId == null || paymentId <= 0) {
            throw new InvalidRequestException("Payment ID phải dương");
        }
        var candidate = payments.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy payment"));
        var root = bookings.findLockedById(candidate.getBooking().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy Booking"));
        em.refresh(root);
        var attempts = payments.findAllLockedByBooking_IdOrderByIdAsc(root.getId());
        attempts.forEach(em::refresh);
        return attempts.stream().filter(p -> p.getId().equals(paymentId)).findFirst()
                .orElseThrow(() -> new ResourceConflictException("Payment đã thay đổi"));
    }

    private RefundGateway.Request request(Payment p) {
        if (p.getRefundRef() == null || p.getRefundRef().isBlank() || p.getTransactionRef() == null
                || p.getTransactionRef().isBlank()
                || p.getPaidAt() == null || p.getRefundReason() == null || p.getRefundAmount() == null
                || p.getRefundAmount().signum() <= 0
                || p.getRefundAmount().compareTo(p.getAmount()) > 0 || !"VND".equals(p.getCurrency())
                || (p.getPaymentStatus() == Payment.PaymentStatus.REFUNDED && p.getRefundedAt() == null)
                || (p.getPaymentStatus() != Payment.PaymentStatus.REFUNDED && p.getRefundedAt() != null)
                || (p.getPaymentStatus() != Payment.PaymentStatus.REFUND_PENDING
                        && p.getPaymentStatus() != Payment.PaymentStatus.REFUND_FAILED
                        && p.getPaymentStatus() != Payment.PaymentStatus.REFUNDED)) {
            throw new ResourceConflictException("Payment chưa có yêu cầu hoàn tiền hợp lệ");
        }
        return new RefundGateway.Request(p.getId(), p.getBooking().getId(), p.getPaymentMethod(), p.getTransactionRef(),
                p.getRefundRef(), p.getRefundAmount(), p.getCurrency());
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED, timeout = 15)
    public Prepared prepare(Long paymentId, Set<Payment.PaymentMethod> available) {
        return prepareLocked(lock(paymentId), available);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED, timeout = 15)
    public Prepared prepareAdminRetry(Long paymentId, Set<Payment.PaymentMethod> available) {
        var actor = access.actor(true);
        if (actor.getRole() != User.UserRole.ADMIN) {
            throw new AccessDeniedException("Chỉ Admin được retry hoàn tiền");
        }
        var p = lock(paymentId);
        if (p.getPaymentStatus() != Payment.PaymentStatus.REFUND_FAILED) {
            throw new ResourceConflictException(
                    "Chỉ retry payment REFUND_FAILED; xem lịch sử nếu đang xử lý hoặc đã hoàn");
        }
        return prepareLocked(p, available);
    }

    private Prepared prepareLocked(Payment p, Set<Payment.PaymentMethod> available) {
        var request = request(p);
        if (p.getPaymentStatus() == Payment.PaymentStatus.REFUNDED) {
            return new Prepared(RefundProgressResponse.from(p), null);
        }
        if (!available.contains(p.getPaymentMethod())) {
            throw new PaymentUnavailableException();
        }
        p.beginRefundRetry();
        p.scheduleRefundAttempt(clock.instant().truncatedTo(ChronoUnit.MICROS), backoff);
        payments.flush();
        return new Prepared(RefundProgressResponse.from(p), request);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true, timeout = 10)
    public java.util.List<Long> candidates(Set<Payment.PaymentMethod> methods, int limit) {
        if (limit < 1 || limit > 200) {
            throw new IllegalArgumentException("Refund batch must be 1..200");
        }
        return dispatch.candidates(clock.instant(), methods, limit);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED, timeout = 15)
    public Prepared prepareDue(Long id, Set<Payment.PaymentMethod> available) {
        var p = lock(id);
        if (p.getPaymentStatus() != Payment.PaymentStatus.REFUND_PENDING || !due(p)) {
            return null;
        }
        if (!available.contains(p.getPaymentMethod())) {
            return null;
        }
        return prepareLocked(p, available);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED, timeout = 15)
    public void deferFailure(Long id) {
        var p = lock(id);
        if (p.getPaymentStatus() == Payment.PaymentStatus.REFUND_PENDING && due(p)) {
            p.scheduleRefundAttempt(clock.instant().truncatedTo(ChronoUnit.MICROS), backoff);
            payments.flush();
        }
    }

    private boolean due(Payment p) {
        return p.getRefundNextAttemptAt() == null || !clock.instant().isBefore(p.getRefundNextAttemptAt());
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED, timeout = 15)
    public RefundProgressResponse record(RefundGateway.Request expected, RefundGateway.Result result) {
        var p = lock(expected.paymentId());
        var actual = request(p);
        if (!actual.equals(expected)) {
            throw new ResourceConflictException("Danh tính yêu cầu hoàn tiền đã thay đổi, cần đối chiếu");
        }
        var safe = result == null ? RefundGateway.Result.unknown() : result.verifiedFor(actual);
        p.recordRefundOutcome(safe.outcome(), clock.instant().truncatedTo(ChronoUnit.MICROS));
        payments.flush();
        return RefundProgressResponse.from(p);
    }
}
