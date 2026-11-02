package vn.staynest.feature.booking;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import vn.staynest.exception.*;
import vn.staynest.feature.booking.dto.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BookingCancellationServiceTest {
    final BookingCancellationTransactions transactions = mock(BookingCancellationTransactions.class);
    final BookingCancellationService service = new BookingCancellationService(transactions);

    BookingCancellationResponse response(String status) {
        return new BookingCancellationResponse(new BookingResponse(1L, 2L, null, null, null, null, 2, 0, null, null,
                null,
                BigDecimal.TEN, BigDecimal.ZERO, BigDecimal.TEN, "VND", status, null, java.util.List.of(), null), null,
                BigDecimal.ZERO, "VND", null, null);
    }

    @Test
    void trimsReasonAndReturnsCommittedResult() {
        var expected = response("CANCELLED");
        when(transactions.cancel(1L, "Change plan")).thenReturn(expected);
        assertSame(expected, service.cancel(1L, new CancelBookingRequest("  Change plan  ")));
        verify(transactions).cancel(1L, "Change plan");
    }

    @Test
    void expiredResultRaisesBusinessConflictAfterTransactionReturns() {
        when(transactions.cancel(1L, "Changed")).thenReturn(response("EXPIRED"));
        assertThrows(ResourceConflictException.class, () -> service.cancel(1L, new CancelBookingRequest("Changed")));
        verify(transactions).cancel(1L, "Changed");
    }

    @Test
    void rejectsBadIdNullBlankAndLongReasonBeforeTransaction() {
        for (Long id : new Long[] { null, 0L, -1L }) {
            assertThrows(InvalidRequestException.class, () -> service.cancel(id, new CancelBookingRequest("Reason")));
        }
        for (String reason : new String[] { null, " ", "a".repeat(256) }) {
            assertThrows(InvalidRequestException.class, () -> service.cancel(1L, new CancelBookingRequest(reason)));
        }
        assertThrows(InvalidRequestException.class, () -> service.cancel(1L, null));
        verifyNoInteractions(transactions);
    }

    @Test
    void convertsDatabaseFailureToSafeConflict() {
        when(transactions.cancel(anyLong(), anyString())).thenThrow(new DataIntegrityViolationException("private SQL"));
        var ex = assertThrows(ResourceConflictException.class,
                () -> service.cancel(1L, new CancelBookingRequest("Reason")));
        assertFalse(ex.getMessage().contains("SQL"));
    }

    @Test
    void preservesScopeFailure() {
        when(transactions.cancel(anyLong(), anyString())).thenThrow(new ResourceNotFoundException("missing"));
        assertThrows(ResourceNotFoundException.class, () -> service.cancel(1L, new CancelBookingRequest("Reason")));
    }
}
