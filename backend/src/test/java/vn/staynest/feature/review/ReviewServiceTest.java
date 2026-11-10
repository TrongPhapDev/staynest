package vn.staynest.feature.review;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import vn.staynest.exception.*;
import vn.staynest.feature.booking.*;
import vn.staynest.feature.partneraccount.*;
import vn.staynest.feature.property.*;
import vn.staynest.feature.user.*;

import java.time.*;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
class ReviewServiceTest {
    final ReviewRepository reviews = mock(ReviewRepository.class);
    final BookingRepository bookings = mock(BookingRepository.class);
    final BookingReadAccess access = mock(BookingReadAccess.class);
    final EntityManager em = mock(EntityManager.class);
    final ReviewService service =
            new ReviewService(
                    reviews,
                    bookings,
                    access,
                    mock(PropertyRepository.class),
                    mock(PartnerRepository.class),
                    em,
                    Clock.fixed(Instant.parse("2026-11-03T00:00:00Z"), ZoneOffset.UTC));
    final User actor = mock(User.class), owner = mock(User.class);
    final Booking booking = mock(Booking.class);

    void arrange() {
        when(access.actor(true)).thenReturn(actor);
        when(bookings.findLockedById(10L)).thenReturn(Optional.of(booking));
        when(booking.getUser()).thenReturn(owner);
        when(actor.getId()).thenReturn(2L);
    }

    @Test
    void cannotReviewAnotherUsersBooking() {
        arrange();
        when(owner.getId()).thenReturn(3L);
        assertThrows(
                ResourceNotFoundException.class,
                () -> service.create(new ReviewService.Create(10L, 5, "Good")));
        verify(reviews, never()).saveAndFlush(any());
    }

    @Test
    void pendingBookingCannotCreateReview() {
        arrange();
        when(owner.getId()).thenReturn(2L);
        when(booking.getStatus()).thenReturn(Booking.BookingStatus.PENDING);
        assertThrows(
                InvalidRequestException.class,
                () -> service.create(new ReviewService.Create(10L, 5, "Good")));
        verify(reviews, never()).saveAndFlush(any());
    }

    @Test
    void duplicateReviewIsConflict() {
        arrange();
        when(owner.getId()).thenReturn(2L);
        when(booking.getId()).thenReturn(10L);
        when(reviews.existsByBooking_Id(10L)).thenReturn(true);
        assertThrows(
                ResourceConflictException.class,
                () -> service.create(new ReviewService.Create(10L, 5, "Good")));
        verify(reviews, never()).saveAndFlush(any());
    }

    @Test
    void completedBookingPersistsReviewWithServerTimestamp() {
        arrange();
        when(owner.getId()).thenReturn(2L);
        when(booking.getStatus()).thenReturn(Booking.BookingStatus.COMPLETED);
        when(reviews.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));
        var result = service.create(new ReviewService.Create(10L, 4, " Good stay "));
        assertEquals(4, result.rating());
        assertEquals("Good stay", result.comment());
        assertEquals(Instant.parse("2026-11-03T00:00:00Z"), result.createdAt());
    }

    @Test
    void oldResponseVersionIsRejected() {
        when(booking.getStatus()).thenReturn(Booking.BookingStatus.COMPLETED);
        var review = new Review(booking, 5, "Good", Instant.now());
        assertThrows(
                ResourceConflictException.class, () -> review.reply("Thank you", 1, Instant.now()));
        assertNull(review.getOwnerResponse());
    }
}
