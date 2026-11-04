package vn.staynest.feature.booking;

import org.springframework.dao.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.annotation.*;
import vn.staynest.exception.*;
import vn.staynest.feature.booking.dto.CreateBookingRequest;

@Service
@PreAuthorize("hasAnyRole('GUEST','PARTNER','ADMIN')")
public class BookingServiceImpl implements BookingService {
    private final BookingRequestValidator validator;
    private final BookingTransactions transactions;

    public BookingServiceImpl(BookingRequestValidator validator, BookingTransactions transactions) {
        this.validator = validator;
        this.transactions = transactions;
    }

    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public BookingCreateResult create(CreateBookingRequest request, String key) {
        var command = validator.normalize(request, key);
        if (command.request().promotionCode() != null) {
            throw new InvalidRequestException("Coupon chưa được hỗ trợ");
        }
        try {
            var replay = transactions.replay(command);
            if (replay != null) {
                return new BookingCreateResult(replay, false);
            }
            try {
                return transactions.create(command);
            } catch (BookingTransactions.ExistingBooking | DataIntegrityViolationException ex) {

                replay = transactions.replay(command);
                if (replay != null) {
                    return new BookingCreateResult(replay, false);
                }
                throw new ResourceConflictException("Dữ liệu đặt phòng xung đột, vui lòng thử lại với cùng key", ex);
            }
        } catch (DataAccessException | TransactionException | jakarta.persistence.PessimisticLockException
                | jakarta.persistence.LockTimeoutException | jakarta.persistence.OptimisticLockException ex) {
            throw new ResourceConflictException("Chưa thể hoàn tất đặt phòng, vui lòng thử lại với cùng key", ex);
        }
    }
}
