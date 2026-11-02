package vn.staynest.feature.booking.read;

import vn.staynest.feature.booking.*;

import org.springframework.dao.DataAccessException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.annotation.*;
import vn.staynest.dto.ResultPageDTO;
import vn.staynest.exception.*;
import vn.staynest.feature.booking.dto.*;

@Service
@PreAuthorize("hasAnyRole('GUEST','PARTNER','ADMIN')")
@Transactional(propagation = Propagation.NOT_SUPPORTED)
public class BookingReadServiceImpl implements BookingReadService {
    private final BookingReadTransactions transactions;

    public BookingReadServiceImpl(BookingReadTransactions transactions) {
        this.transactions = transactions;
    }

    @Override
    public ResultPageDTO<BookingSummaryResponse> my(Booking.BookingStatus status, int page, int size, String sort) {
        return list(new BookingListQuery(BookingListQuery.View.MY, null, status, page, size, sort));
    }

    @Override
    @PreAuthorize("hasAnyRole('PARTNER','ADMIN')")
    public ResultPageDTO<BookingSummaryResponse> property(Long propertyId, Booking.BookingStatus status, int page,
            int size, String sort) {
        return list(new BookingListQuery(BookingListQuery.View.PROPERTY, propertyId, status, page, size, sort));
    }

    @Override
    @PreAuthorize("hasRole('ADMIN')")
    public ResultPageDTO<BookingSummaryResponse> all(Long propertyId, Booking.BookingStatus status, int page, int size,
            String sort) {
        return list(new BookingListQuery(BookingListQuery.View.ADMIN, propertyId, status, page, size, sort));
    }

    private ResultPageDTO<BookingSummaryResponse> list(BookingListQuery query) {
        return safe(() -> {
            for (int attempt = 0; attempt < 3; attempt++) {
                var read = transactions.page(query);
                if (read.overdueIds().isEmpty()) {
                    return read.page();
                }
                                                                                            
                         
                for (Long id : read.overdueIds()) {
                    transactions.expireScoped(id);
                }
            }
            throw new ResourceConflictException("Danh sách thay đổi trong lúc đọc, vui lòng tải lại");
        });
    }

    @Override
    public BookingResponse detail(Long id) {
        if (id == null || id <= 0) {
            throw new InvalidRequestException("Booking ID phải dương");
        }
        return safe(() -> {
            for (int attempt = 0; attempt < 3; attempt++) {
                var read = transactions.detail(id);
                if (read.overdueId() == null) {
                    return read.response();
                }
                transactions.expireScoped(read.overdueId());
            }
            throw new ResourceConflictException("Đơn thay đổi trong lúc đọc, vui lòng tải lại");
        });
    }

    private <T> T safe(java.util.function.Supplier<T> action) {
        try {
            return action.get();
        } catch (DataAccessException | TransactionException | jakarta.persistence.PessimisticLockException
                | jakarta.persistence.LockTimeoutException | jakarta.persistence.OptimisticLockException ex) {
            throw new ResourceConflictException("Chưa thể đọc/xử lý đơn, vui lòng thử lại", ex);
        }
    }
}
