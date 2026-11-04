package vn.staynest.feature.booking;

import org.springframework.dao.DataAccessException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.annotation.*;
import vn.staynest.exception.*;
import vn.staynest.feature.booking.dto.BookingStayResponse;

@Service
@PreAuthorize("hasAnyRole('PARTNER','ADMIN')")
@Transactional(propagation=Propagation.NOT_SUPPORTED)
public class BookingStayService {
    private final BookingStayTransactions transactions;
    public BookingStayService(BookingStayTransactions transactions) {this.transactions=transactions;}
    public BookingStayResponse checkIn(Long id) {
        if(id==null || id<=0) {throw new InvalidRequestException("Booking ID phải dương");}
        try {return transactions.checkIn(id);}
        catch(DataAccessException | TransactionException | jakarta.persistence.PessimisticLockException
                | jakarta.persistence.LockTimeoutException | jakarta.persistence.OptimisticLockException ex) {
            throw new ResourceConflictException("Chưa thể check-in, vui lòng thử lại",ex);
        }
    }
    public BookingStayResponse complete(Long id) {
        if(id==null || id<=0) {throw new InvalidRequestException("Booking ID phải dương");}
        try {return transactions.complete(id);}
        catch(DataAccessException | TransactionException | jakarta.persistence.PessimisticLockException
                | jakarta.persistence.LockTimeoutException | jakarta.persistence.OptimisticLockException ex) {
            throw new ResourceConflictException("Chưa thể hoàn tất lưu trú, vui lòng thử lại",ex);
        }
    }
    public BookingStayResponse noShow(Long id) {
        if(id==null || id<=0) {throw new InvalidRequestException("Booking ID phải dương");}
        try {return transactions.noShow(id);}
        catch(DataAccessException | TransactionException | jakarta.persistence.PessimisticLockException
                | jakarta.persistence.LockTimeoutException | jakarta.persistence.OptimisticLockException ex) {
            throw new ResourceConflictException("Chưa thể xác nhận no-show, vui lòng thử lại",ex);
        }
    }
}
