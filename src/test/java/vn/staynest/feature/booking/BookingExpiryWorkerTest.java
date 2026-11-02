package vn.staynest.feature.booking;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BookingExpiryWorkerTest {
    final BookingExpiryTransactions transactions = mock(BookingExpiryTransactions.class);
    final BookingExpiryWorker worker = new BookingExpiryWorker(transactions);

    @Test
    void isolatedFailureDoesNotStopLaterBookings() {
        when(transactions.candidates(3)).thenReturn(List.of(1L, 2L, 3L));
        when(transactions.expire(1L)).thenReturn(true);
        when(transactions.expire(2L)).thenThrow(new IllegalStateException("fixture"));
        when(transactions.expire(3L)).thenReturn(true);
        assertEquals(new BookingExpiryWorker.BatchResult(3, 2, 1), worker.runBatch(3));
        verify(transactions).expire(3L);
    }

    @Test
    void staleCandidatesAreNoops() {
        when(transactions.candidates(2)).thenReturn(List.of(1L, 2L));
        when(transactions.expire(2L)).thenReturn(true);
        assertEquals(new BookingExpiryWorker.BatchResult(2, 1, 0), worker.runBatch(2));
    }

    @Test
    void emptyBatchStopsWithoutWrites() {
        when(transactions.candidates(50)).thenReturn(List.of());
        assertEquals(new BookingExpiryWorker.BatchResult(0, 0, 0), worker.runBatch(50));
        verify(transactions, never()).expire(anyLong());
    }

    @Test
    void invalidBatchDoesNotQuery() {
        for (int size : new int[] { 0, -1, 201 }) {
            assertThrows(IllegalArgumentException.class, () -> worker.runBatch(size));
        }
        verifyNoInteractions(transactions);
    }
}
