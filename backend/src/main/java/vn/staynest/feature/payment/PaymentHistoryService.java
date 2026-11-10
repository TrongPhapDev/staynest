package vn.staynest.feature.payment;

import java.time.Clock;
import jakarta.persistence.EntityManager;
import org.springframework.dao.DataAccessException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.annotation.*;
import vn.staynest.exception.InvalidRequestException;
import vn.staynest.exception.ResourceConflictException;
import vn.staynest.exception.ResourceNotFoundException;
import vn.staynest.feature.booking.*;
import vn.staynest.feature.booking.read.BookingReadRepository;
import vn.staynest.feature.booking.read.BookingReadTransactions;
import vn.staynest.feature.payment.dto.PaymentHistoryResponse;

@Service
@PreAuthorize("hasAnyRole('GUEST','PARTNER','ADMIN')")
@Transactional(propagation = Propagation.NOT_SUPPORTED)
public class PaymentHistoryService {
    private final PaymentHistoryTransactions transactions;
    private final BookingReadTransactions bookingTransactions;

    public PaymentHistoryService(PaymentHistoryTransactions transactions, BookingReadTransactions bookingTransactions) {
        this.transactions = transactions;
        this.bookingTransactions = bookingTransactions;
    }

    public PaymentHistoryResponse history(Long bookingId, int page, int size, String sort) {
        var query = new PaymentHistoryQuery(bookingId, page, size, sort);
        try {
            for (int attempt = 0; attempt < 3; attempt++) {
                var read = transactions.read(query);
                if (read.overdueId() == null) {
                    return read.response();
                }
                bookingTransactions.expireScoped(read.overdueId());
            }
            throw new ResourceConflictException("Booking thay đổi trong lúc đọc lịch sử thanh toán, vui lòng tải lại");
        } catch (DataAccessException | TransactionException | jakarta.persistence.PessimisticLockException
                | jakarta.persistence.LockTimeoutException | jakarta.persistence.OptimisticLockException ex) {
            throw new ResourceConflictException("Chưa thể đọc/xử lý lịch sử thanh toán, vui lòng thử lại", ex);
        }
    }
}

record PaymentHistoryQuery(Long bookingId, int page, int size, String sort) {
    public PaymentHistoryQuery {
        if (bookingId == null || bookingId <= 0 || page < 0 || size < 1 || size > 50
                || (long) page * size > Integer.MAX_VALUE || !"id,desc".equals(sort)) {
            throw new InvalidRequestException(
                    "Booking ID phải dương; page >=0, size 1–50, offset hợp lệ và sort=id,desc");
        }
    }
}

@Service
class PaymentHistoryTransactions {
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
