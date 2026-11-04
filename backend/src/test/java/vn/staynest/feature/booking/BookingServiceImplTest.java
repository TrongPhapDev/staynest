package vn.staynest.feature.booking;

import org.junit.jupiter.api.*;
import org.springframework.dao.*;
import vn.staynest.exception.*;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

class BookingServiceImplTest {
    BookingTestFixture f;
    BookingTransactions transactions;
    BookingServiceImpl service;

    @BeforeEach
    void setup() {
        f = new BookingTestFixture();
        transactions = mock(BookingTransactions.class);
        service = new BookingServiceImpl(f.validator, transactions);
    }

    @AfterEach
    void close() {
        f.close();
    }

    @Test
    void existingResultReturnsReplayWithoutCreation() {
        var response = mock(vn.staynest.feature.booking.dto.BookingResponse.class);
        when(transactions.replay(any())).thenReturn(response);
        var result = service.create(f.request(), "key");
        assertFalse(result.created());
        assertSame(response, result.booking());
        verify(transactions, never()).create(any());
    }

    @Test
    void newResultIsReturnedOnlyAfterCreateProxyCompletes() {
        var result = new BookingCreateResult(null, true);
        when(transactions.create(any())).thenReturn(result);
        assertSame(result, service.create(f.request(), "key"));
        var order = inOrder(transactions);
        order.verify(transactions).replay(any());
        order.verify(transactions).create(any());
    }

    @Test
    void markerOrUniqueConflictReadsWinnerThroughANewProxyCall() {
        for (RuntimeException conflict : new RuntimeException[] { new BookingTransactions.ExistingBooking(),
                new DataIntegrityViolationException("unique") }) {
            reset(transactions);
            var response = mock(vn.staynest.feature.booking.dto.BookingResponse.class);
            when(transactions.replay(any())).thenReturn(null, response);
            when(transactions.create(any())).thenThrow(conflict);
            assertFalse(service.create(f.request(), "key").created());
            verify(transactions, times(2)).replay(any());
        }
    }

    @Test
    void integrityFailureWithoutWinnerDoesNotBecomeSuccess() {
        when(transactions.create(any())).thenThrow(new DataIntegrityViolationException("child FK"));
        assertThrows(ResourceConflictException.class, () -> service.create(f.request(), "key"));
        verify(transactions, times(2)).replay(any());
    }

    @Test
    void couponAndBadKeyNeverStartTransaction() {
        assertThrows(InvalidRequestException.class, () -> service.create(f.request(), " "));
        assertThrows(InvalidRequestException.class,
                () -> service.create(f.request(f.in, f.in.plusDays(3), 2, 4, 2, "SALE"), "key"));
        verifyNoInteractions(transactions);
    }

    @Test
    void mismatchedIntentConflictIsNotRetriedOrCreated() {
        when(transactions.replay(any())).thenThrow(new ResourceConflictException("payload differs"));
        assertThrows(ResourceConflictException.class, () -> service.create(f.request(), "key"));
        verify(transactions, never()).create(any());
    }

    @Test
    void infrastructureFailureHasSafeConflictMessage() {
        when(transactions.replay(any())).thenThrow(new CannotAcquireLockException("internal SQL"));
        var failure = assertThrows(ResourceConflictException.class, () -> service.create(f.request(), "key"));
        assertFalse(failure.getMessage().contains("SQL"));
    }

    @Test
    void normalizationForReplayDoesNotRejectOriginalPastDates() {
        var response = mock(vn.staynest.feature.booking.dto.BookingResponse.class);
        when(transactions.replay(any())).thenReturn(response);
        assertFalse(service.create(f.request(f.in.minusYears(1), f.in.minusYears(1).plusDays(1), 1, 1, 0, null), "key")
                .created());
    }
}
