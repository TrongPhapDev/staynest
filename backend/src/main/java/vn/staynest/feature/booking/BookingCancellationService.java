package vn.staynest.feature.booking;

import org.springframework.dao.DataAccessException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.annotation.*;
import vn.staynest.exception.*;
import vn.staynest.feature.booking.dto.*;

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
