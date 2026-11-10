package vn.staynest.feature.payment;

import vn.staynest.feature.payment.gateway.PaymentGateway;
import vn.staynest.feature.payment.gateway.PaymentGatewayRegistry;

import java.time.Clock;
import java.util.List;
import jakarta.persistence.EntityManager;
import org.slf4j.*;
import org.springframework.dao.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.annotation.*;
import vn.staynest.exception.*;
import vn.staynest.feature.booking.*;
import vn.staynest.feature.payment.dto.*;
import vn.staynest.feature.user.User;

@Service
@PreAuthorize("hasRole('GUEST')")
@Transactional(propagation = Propagation.NOT_SUPPORTED)
public class PaymentInitiationService {
    public record Result(int httpStatus, PaymentInitiationResponse response) {
    }

    private static final Logger log = LoggerFactory.getLogger(PaymentInitiationService.class);
    private final PaymentInitiationTransactions transactions;
    private final PaymentGatewayRegistry gateways;

    public PaymentInitiationService(PaymentInitiationTransactions transactions, PaymentGatewayRegistry gateways) {
        this.transactions = transactions;
        this.gateways = gateways;
    }

    public Result resume(Long bookingId) {
        if (bookingId == null || bookingId <= 0) throw new InvalidRequestException("Booking ID không hợp lệ");
        var prepared = transactions.resume(bookingId);
        check(prepared);
        return new Result(prepared.response().paymentUrl() == null ? 202 : 200, prepared.response());
    }

    public Result initiate(InitiatePaymentRequest input, String key) {
        var command = PaymentAttemptCommand.from(input, key);
        var gateway = gateways.find(command.paymentMethod());
        PaymentInitiationTransactions.Prepared prepared;
        try {
            try {
                prepared = transactions.prepare(command, gateway.isPresent());
            } catch (DataIntegrityViolationException duplicate) {
                prepared = transactions.prepare(command, gateway.isPresent());
            }
        } catch (DataAccessException | TransactionException | jakarta.persistence.PessimisticLockException
                | jakarta.persistence.LockTimeoutException ex) {
            throw new ResourceConflictException("Chưa thể khởi tạo thanh toán, vui lòng thử lại", ex);
        }
        check(prepared);
        if (!prepared.callGateway()) {
            return new Result(200, prepared.response());
        }
        var request = prepared.response().gatewayRequest();
        PaymentGateway.Result result;
        try {
            result = gateway.orElseThrow(PaymentUnavailableException::new).initiate(request);
            result = result == null ? PaymentGateway.Result.unknown() : result.sanitized();
        } catch (Exception ex) {
            log.warn("Payment initiation outcome unknown for payment {}", request.paymentId());
            result = PaymentGateway.Result.unknown();
        }
        PaymentInitiationTransactions.Prepared recorded;
        try {
            recorded = transactions.record(request, result);
        } catch (DataAccessException | TransactionException | jakarta.persistence.PessimisticLockException
                | jakarta.persistence.LockTimeoutException ex) {
            log.warn("Payment initiation result not persisted for payment {}", request.paymentId());
            return new Result(202, prepared.response().uncertain());
        }
        check(recorded);
        var response = recorded.response();
        boolean unknown = response.paymentStatus() == Payment.PaymentStatus.PENDING && response.paymentUrl() == null;
        return new Result(unknown ? 202 : prepared.created() ? 201 : 200, response);
    }

    private void check(PaymentInitiationTransactions.Prepared prepared) {
        if (prepared.rejection() == null) {
            return;
        }
        switch (prepared.rejection()) {
            case ACTIVE -> throw new ActivePaymentConflictException(prepared.activeId());
            case HASH -> throw new ResourceConflictException("Idempotency-Key đã được dùng với nội dung khác");
            case STATE ->
                throw new ResourceConflictException("Booking không còn PENDING hoặc đã hết hạn để thanh toán");
            case UNAVAILABLE -> throw new PaymentUnavailableException();
        }
    }
}

@Service
class PaymentInitiationTransactions {
    public enum Rejection {
        STATE, HASH, ACTIVE, UNAVAILABLE
    }

    public record Prepared(PaymentInitiationResponse response, boolean created, boolean callGateway,
            Rejection rejection, Long activeId) {
    }

    private record Locked(Booking root, List<Payment> attempts) {
    }

    private final BookingReadAccess access;
    private final BookingRepository bookings;
    private final PaymentRepository payments;
    private final BookingDetailRepository details;
    private final BookingExpiration expiration;
    private final PaymentAttemptFactory factory;
    private final EntityManager em;
    private final Clock clock;

    public PaymentInitiationTransactions(BookingReadAccess access, BookingRepository bookings,
            PaymentRepository payments,
            BookingDetailRepository details, BookingExpiration expiration, PaymentAttemptFactory factory,
            EntityManager em, Clock clock) {
        this.access = access;
        this.bookings = bookings;
        this.payments = payments;
        this.details = details;
        this.expiration = expiration;
        this.factory = factory;
        this.em = em;
        this.clock = clock;
    }

    private Locked lock(Long bookingId) {
        var actor = access.actor(true);
        if (actor.getRole() != User.UserRole.GUEST) {
            throw new AccessDeniedException("Chỉ khách được thanh toán đơn của mình");
        }
        var candidate = bookings.findById(bookingId).orElseThrow(this::missing);
        if (!actor.getId().equals(candidate.getUser().getId())) {
            throw missing();
        }
        var root = bookings.findLockedById(bookingId).orElseThrow(this::missing);
        em.refresh(root);
        if (!actor.getId().equals(root.getUser().getId())) {
            throw missing();
        }
        var attempts = payments.findAllLockedByBooking_IdOrderByIdAsc(bookingId);
        attempts.forEach(em::refresh);
        return new Locked(root, attempts);
    }

    private void expire(Booking root) {
        if (root.getStatus() == Booking.BookingStatus.PENDING && !clock.instant().isBefore(root.getExpiresAt())) {
            expiration.expireLocked(root, details.findAllByBooking_IdOrderByStayDateAsc(root.getId()));
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED, timeout = 15)
    public Prepared resume(Long bookingId) {
        var locked = lock(bookingId);
        expire(locked.root());
        if (locked.root().getStatus() != Booking.BookingStatus.PENDING) return reject(Rejection.STATE, null);
        for (var payment : locked.attempts()) {
            if (payment.getPaymentStatus() == Payment.PaymentStatus.PENDING) {
                return new Prepared(PaymentInitiationResponse.from(payment, locked.root()), false, false, null, null);
            }
        }
        return reject(Rejection.STATE, null);
    }

    private Prepared reject(Rejection reason, Long activeId) {
        return new Prepared(null, false, false, reason, activeId);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED, timeout = 15)
    public Prepared prepare(PaymentAttemptCommand command, boolean gatewayAvailable) {
        var locked = lock(command.bookingId());
        var root = locked.root();
        expire(root);
        if (root.getStatus() != Booking.BookingStatus.PENDING) {
            return reject(Rejection.STATE, null);
        }
        for (var payment : locked.attempts()) {
            if (payment.getIdempotencyKey().equals(command.idempotencyKey())) {
                if (!payment.getRequestHash().equals(command.requestHash())) {
                    return reject(Rejection.HASH, null);
                }
                boolean call = payment.getPaymentStatus() == Payment.PaymentStatus.PENDING
                        && payment.getPaymentUrl() == null;
                if (call && !gatewayAvailable) {
                    return reject(Rejection.UNAVAILABLE, null);
                }
                return new Prepared(PaymentInitiationResponse.from(payment, root), false, call, null, null);
            }
        }
        for (var payment : locked.attempts()) {
            if (payment.getPaymentStatus() == Payment.PaymentStatus.PENDING) {
                return reject(Rejection.ACTIVE, payment.getId());
            }
        }
        if (!gatewayAvailable) {
            return reject(Rejection.UNAVAILABLE, null);
        }
        var now = clock.instant();
        if (!now.isBefore(root.getExpiresAt())) {
            expire(root);
            return reject(Rejection.STATE, null);
        }
        var payment = payments.saveAndFlush(factory.create(root, command, now));
        return new Prepared(PaymentInitiationResponse.from(payment, root), true, true, null, null);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED, timeout = 15)
    public Prepared record(PaymentGateway.Request request, PaymentGateway.Result result) {
        var locked = lock(request.bookingId());
        var root = locked.root();
        var payment = locked.attempts().stream()
                .filter(p -> p.getId().equals(request.paymentId()) && p.getRequestRef().equals(request.requestRef()))
                .findFirst().orElseThrow(this::missing);

        payment.recordInitiation(result);
        payments.flush();
        expire(root);
        if (root.getStatus() != Booking.BookingStatus.PENDING) {
            return reject(Rejection.STATE, null);
        }
        return new Prepared(PaymentInitiationResponse.from(payment, root), false, false, null, null);
    }

    private ResourceNotFoundException missing() {
        return new ResourceNotFoundException("Không tìm thấy Booking/payment trong phạm vi truy cập");
    }
}
