package vn.staynest.feature.payment;

import org.springframework.dao.DataAccessException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.annotation.*;
import vn.staynest.exception.ResourceConflictException;
import vn.staynest.feature.booking.BookingReadTransactions;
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
