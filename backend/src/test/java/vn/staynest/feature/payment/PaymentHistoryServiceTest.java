package vn.staynest.feature.payment;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.dao.CannotAcquireLockException;
import vn.staynest.dto.ResultPageDTO;
import vn.staynest.exception.*;
import vn.staynest.feature.booking.*;
import vn.staynest.feature.booking.read.BookingReadTransactions;
import vn.staynest.feature.payment.dto.PaymentHistoryResponse;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PaymentHistoryServiceTest {
    final PaymentHistoryTransactions transactions = mock(PaymentHistoryTransactions.class);
    final BookingReadTransactions expiry = mock(BookingReadTransactions.class);
    final PaymentHistoryService service = new PaymentHistoryService(transactions, expiry);
    final PaymentHistoryQuery query = new PaymentHistoryQuery(1L, 0, 10, "id,desc");

    PaymentHistoryResponse response() {
        return new PaymentHistoryResponse(1L, Booking.BookingStatus.PENDING, null, null,
                ResultPageDTO.of(List.of(), 0, 10, 0));
    }

    @Test
    void normalHistoryReturnsSnapshotWithoutWriteTransaction() {
        var response = response();
        when(transactions.read(query)).thenReturn(new PaymentHistoryTransactions.Read(response, null));
        assertSame(response, service.history(1L, 0, 10, "id,desc"));
        verifyNoInteractions(expiry);
    }

    @Test
    void overdueBookingExpiresBetweenTwoSeparateReads() {
        when(transactions.read(query)).thenReturn(new PaymentHistoryTransactions.Read(null, 1L))
                .thenReturn(new PaymentHistoryTransactions.Read(response(), null));
        service.history(1L, 0, 10, "id,desc");
        var order = inOrder(transactions, expiry);
        order.verify(transactions).read(query);
        order.verify(expiry).expireScoped(1L);
        order.verify(transactions).read(query);
    }

    @Test
    void unstableReadHasBoundedRetries() {
        when(transactions.read(query)).thenReturn(new PaymentHistoryTransactions.Read(null, 1L));
        assertThrows(ResourceConflictException.class, () -> service.history(1L, 0, 10, "id,desc"));
        verify(transactions, times(3)).read(query);
        verify(expiry, times(3)).expireScoped(1L);
    }

    @Test
    void invalidQueryStopsBeforeAnyTransaction() {
        for (Long id : new Long[] { null, 0L, -1L }) {
            assertThrows(InvalidRequestException.class, () -> service.history(id, 0, 10, "id,desc"));
        }
        for (int[] pair : new int[][] { { -1, 10 }, { 0, 0 }, { 0, 51 }, { Integer.MAX_VALUE, 50 } }) {
            assertThrows(InvalidRequestException.class, () -> service.history(1L, pair[0], pair[1], "id,desc"));
        }
        assertThrows(InvalidRequestException.class, () -> service.history(1L, 0, 10, "requestRef,asc"));
        verifyNoInteractions(transactions, expiry);
    }

    @Test
    void databaseErrorIsSafeConflict() {
        when(transactions.read(query)).thenThrow(new CannotAcquireLockException("private SQL"));
        var error = assertThrows(ResourceConflictException.class, () -> service.history(1L, 0, 10, "id,desc"));
        assertFalse(error.getMessage().contains("SQL"));
        verifyNoInteractions(expiry);
    }

    @Test
    void scopeFailureDoesNotTriggerExpiry() {
        when(transactions.read(query)).thenThrow(new ResourceNotFoundException("out of scope"));
        assertThrows(ResourceNotFoundException.class, () -> service.history(1L, 0, 10, "id,desc"));
        verifyNoInteractions(expiry);
    }
}
