package vn.staynest.feature.booking;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;
import vn.staynest.exception.*;
import vn.staynest.feature.booking.dto.BookingStayResponse;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BookingCheckInTest {
    final Instant start = Instant.parse("2026-11-01T07:00:00Z"), end = Instant.parse("2026-11-03T05:00:00Z");

    Booking booking(Booking.BookingStatus status) {
        var b = new Booking();
        ReflectionTestUtils.setField(b, "status", status);
        ReflectionTestUtils.setField(b, "checkInAt", start);
        ReflectionTestUtils.setField(b, "checkOutAt", end);
        return b;
    }

    @Test
    void initialCheckInOpensAtEqualityButClosesAtCheckoutEquality() {
        assertThrows(ResourceConflictException.class,
                () -> booking(Booking.BookingStatus.CONFIRMED).checkIn(start.minusNanos(1)));
        var b = booking(Booking.BookingStatus.CONFIRMED);
        assertTrue(b.checkIn(start));
        assertEquals(Booking.BookingStatus.CHECKED_IN, b.getStatus());
        assertThrows(ResourceConflictException.class, () -> booking(Booking.BookingStatus.CONFIRMED).checkIn(end));
    }

    @Test
    void otherStatesCannotBeTurnedIntoCheckedIn() {
        for (var state : new Booking.BookingStatus[] { Booking.BookingStatus.PENDING, Booking.BookingStatus.CANCELLED,
                Booking.BookingStatus.EXPIRED, Booking.BookingStatus.COMPLETED, Booking.BookingStatus.NO_SHOW }) {
            var b = booking(state);
            assertThrows(ResourceConflictException.class, () -> b.checkIn(start));
            assertEquals(state, b.getStatus());
        }
    }

    @Test
    void checkedInReplayIsNoopEvenAfterOriginalWindow() {
        var b = booking(Booking.BookingStatus.CHECKED_IN);
        assertFalse(b.checkIn(end.plusSeconds(10)));
        assertEquals(Booking.BookingStatus.CHECKED_IN, b.getStatus());
    }

    @Test
    void missingWindowFailsClosed() {
        var b = booking(Booking.BookingStatus.CONFIRMED);
        ReflectionTestUtils.setField(b, "checkOutAt", null);
        assertThrows(ResourceConflictException.class, () -> b.checkIn(start));
    }

    @Test
    void facadeValidatesIdBeforeTransaction() {
        var tx = mock(BookingStayTransactions.class);
        var service = new BookingStayService(tx);
        for (Long id : new Long[] { null, 0L, -1L }) {
            assertThrows(InvalidRequestException.class, () -> service.checkIn(id));
        }
        verifyNoInteractions(tx);
    }

    @Test
    void facadeReturnsCommittedResult() {
        var tx = mock(BookingStayTransactions.class);
        var expected = new BookingStayResponse(1L, 2L, "CHECKED_IN", start, end);
        when(tx.checkIn(1L)).thenReturn(expected);
        assertSame(expected, new BookingStayService(tx).checkIn(1L));
    }

    @Test
    void facadeConvertsDatabaseFailureToSafeConflict() {
        var tx = mock(BookingStayTransactions.class);
        when(tx.checkIn(1L)).thenThrow(new DataIntegrityViolationException("private SQL"));
        assertFalse(assertThrows(ResourceConflictException.class, () -> new BookingStayService(tx).checkIn(1L))
                .getMessage().contains("SQL"));
    }

    @Test
    void completeRequiresCheckoutButAllowsEqualityAndLater() {
        assertThrows(ResourceConflictException.class,
                () -> booking(Booking.BookingStatus.CHECKED_IN).complete(end.minusNanos(1)));
        var b = booking(Booking.BookingStatus.CHECKED_IN);
        assertTrue(b.complete(end));
        assertEquals(Booking.BookingStatus.COMPLETED, b.getStatus());
        assertTrue(booking(Booking.BookingStatus.CHECKED_IN).complete(end.plusSeconds(1)));
    }

    @Test
    void completeRejectsEveryOtherNonTargetState() {
        for (var state : new Booking.BookingStatus[] { Booking.BookingStatus.PENDING, Booking.BookingStatus.CONFIRMED,
                Booking.BookingStatus.CANCELLED, Booking.BookingStatus.EXPIRED, Booking.BookingStatus.NO_SHOW }) {
            var b = booking(state);
            assertThrows(ResourceConflictException.class, () -> b.complete(end));
            assertEquals(state, b.getStatus());
        }
    }

    @Test
    void completedReplayDoesNotTransitionAgainEvenIfClockMovesBack() {
        assertFalse(booking(Booking.BookingStatus.COMPLETED).complete(start));
    }

    @Test
    void completeWithMissingCheckoutFailsClosed() {
        var b = booking(Booking.BookingStatus.CHECKED_IN);
        ReflectionTestUtils.setField(b, "checkOutAt", null);
        assertThrows(ResourceConflictException.class, () -> b.complete(end));
    }

    @Test
    void completeFacadeValidatesIdsAndUsesCorrectTransactionMethod() {
        var tx = mock(BookingStayTransactions.class);
        var service = new BookingStayService(tx);
        for (Long id : new Long[] { null, 0L, -1L }) {
            assertThrows(InvalidRequestException.class, () -> service.complete(id));
        }
        verifyNoInteractions(tx);
        var response = new BookingStayResponse(1L, 2L, "COMPLETED", start, end);
        when(tx.complete(1L)).thenReturn(response);
        assertSame(response, service.complete(1L));
        verify(tx, never()).checkIn(any());
    }

    @Test
    void completeDatabaseFailureIsSafeConflict() {
        var tx = mock(BookingStayTransactions.class);
        when(tx.complete(1L)).thenThrow(new DataIntegrityViolationException("private SQL"));
        assertFalse(assertThrows(ResourceConflictException.class, () -> new BookingStayService(tx).complete(1L))
                .getMessage().contains("SQL"));
    }

    @Test
    void noShowStartsAtArrivalEqualityAndHasNoCheckoutUpperBound() {
        assertThrows(ResourceConflictException.class,
                () -> booking(Booking.BookingStatus.CONFIRMED).noShow(start.minusNanos(1)));
        var b = booking(Booking.BookingStatus.CONFIRMED);
        assertTrue(b.noShow(start));
        assertEquals(Booking.BookingStatus.NO_SHOW, b.getStatus());
        assertTrue(booking(Booking.BookingStatus.CONFIRMED).noShow(end.plusSeconds(1)));
    }

    @Test
    void noShowCannotOverwriteOtherNonTargetStates() {
        for (var state : new Booking.BookingStatus[] { Booking.BookingStatus.PENDING, Booking.BookingStatus.CHECKED_IN,
                Booking.BookingStatus.COMPLETED, Booking.BookingStatus.CANCELLED, Booking.BookingStatus.EXPIRED }) {
            var b = booking(state);
            assertThrows(ResourceConflictException.class, () -> b.noShow(start));
            assertEquals(state, b.getStatus());
        }
    }

    @Test
    void noShowReplayIsNoopAndMissingArrivalFailsClosed() {
        assertFalse(booking(Booking.BookingStatus.NO_SHOW).noShow(start.minusSeconds(100)));
        var b = booking(Booking.BookingStatus.CONFIRMED);
        ReflectionTestUtils.setField(b, "checkInAt", null);
        assertThrows(ResourceConflictException.class, () -> b.noShow(start));
    }

    @Test
    void noShowFacadeRejectsBadIdsAndDelegatesOnlyNoShow() {
        var tx = mock(BookingStayTransactions.class);
        var service = new BookingStayService(tx);
        for (Long id : new Long[] { null, 0L, -1L }) {
            assertThrows(InvalidRequestException.class, () -> service.noShow(id));
        }
        verifyNoInteractions(tx);
        var response = new BookingStayResponse(1L, 2L, "NO_SHOW", start, end);
        when(tx.noShow(1L)).thenReturn(response);
        assertSame(response, service.noShow(1L));
        verify(tx, never()).complete(any());
        verify(tx, never()).checkIn(any());
    }

    @Test
    void noShowFacadeMapsDatabaseFailureToSafeConflict() {
        var tx = mock(BookingStayTransactions.class);
        when(tx.noShow(1L)).thenThrow(new DataIntegrityViolationException("private SQL"));
        assertFalse(assertThrows(ResourceConflictException.class, () -> new BookingStayService(tx).noShow(1L))
                .getMessage().contains("SQL"));
    }
}
