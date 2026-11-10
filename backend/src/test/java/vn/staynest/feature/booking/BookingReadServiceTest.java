package vn.staynest.feature.booking;

import vn.staynest.feature.booking.read.BookingListQuery;
import vn.staynest.feature.booking.read.BookingReadRepository;
import vn.staynest.feature.booking.read.BookingReadService;
import vn.staynest.feature.booking.read.BookingReadTransactions;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.dao.CannotAcquireLockException;
import vn.staynest.dto.ResultPageDTO;
import vn.staynest.exception.*;
import vn.staynest.feature.booking.dto.*;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

class BookingReadServiceTest {
    BookingReadTransactions transactions=mock(BookingReadTransactions.class);
    BookingReadService service=new BookingReadService(transactions);
    ResultPageDTO<BookingSummaryResponse> empty() {return ResultPageDTO.of(List.of(),0,10,0);}
    @Test void normalListUsesScopedQueryWithoutExpiryWrites() {
        var page=empty();when(transactions.page(any())).thenReturn(new BookingReadRepository.PageRead(page,List.of()));
        assertSame(page,service.my(null,0,10,"createdAt,desc"));
        verify(transactions).page(new BookingListQuery(BookingListQuery.View.MY,null,null,0,10,"createdAt,desc"));verify(transactions,never()).expireScoped(any());
    }
    @Test void selectedOverdueRowsExpireThenPageIsReadAgain() {
        var page=empty();when(transactions.page(any())).thenReturn(new BookingReadRepository.PageRead(page,List.of(2L,3L)),new BookingReadRepository.PageRead(page,List.of()));
        service.my(Booking.BookingStatus.EXPIRED,0,10,"createdAt,desc");
        var order=inOrder(transactions);order.verify(transactions).page(any());order.verify(transactions).expireScoped(2L);order.verify(transactions).expireScoped(3L);order.verify(transactions).page(any());
    }
    @Test void unstablePageHasBoundedRetries() {
        when(transactions.page(any())).thenReturn(new BookingReadRepository.PageRead(empty(),List.of(1L)));
        assertThrows(ResourceConflictException.class,()->service.my(null,0,10,"createdAt,desc"));verify(transactions,times(3)).page(any());verify(transactions,times(3)).expireScoped(1L);
    }
    @Test void detailExpiresInSeparateCallBeforeReturningData() {
        var response=mock(BookingResponse.class);when(transactions.detail(1L)).thenReturn(new BookingReadTransactions.DetailRead(null,1L),new BookingReadTransactions.DetailRead(response,null));
        assertSame(response,service.detail(1L));verify(transactions).expireScoped(1L);verify(transactions,times(2)).detail(1L);
    }
    @Test void unauthorizedDetailDoesNotExpireAnything() {
        when(transactions.detail(2L)).thenThrow(new ResourceNotFoundException("missing"));assertThrows(ResourceNotFoundException.class,()->service.detail(2L));verify(transactions,never()).expireScoped(any());
    }
    @Test void paginationSortAndIdsAreRejectedBeforeTransactions() {
        assertThrows(InvalidRequestException.class,()->service.my(null,-1,10,"createdAt,desc"));
        assertThrows(InvalidRequestException.class,()->service.my(null,0,51,"createdAt,desc"));
        assertThrows(InvalidRequestException.class,()->service.my(null,Integer.MAX_VALUE,50,"createdAt,desc"));
        assertThrows(InvalidRequestException.class,()->service.my(null,0,10,"contactEmail,asc"));
        assertThrows(InvalidRequestException.class,()->service.property(null,null,0,10,"createdAt,desc"));
        assertThrows(InvalidRequestException.class,()->service.detail(0L));verifyNoInteractions(transactions);
    }
    @Test void adminAndPropertyViewsPreserveFilters() {
        when(transactions.page(any())).thenReturn(new BookingReadRepository.PageRead(empty(),List.of()));
        service.all(4L,Booking.BookingStatus.CONFIRMED,0,10,"createdAt,desc");service.property(4L,null,1,2,"createdAt,desc");
        verify(transactions).page(new BookingListQuery(BookingListQuery.View.ADMIN,4L,Booking.BookingStatus.CONFIRMED,0,10,"createdAt,desc"));
        verify(transactions).page(new BookingListQuery(BookingListQuery.View.PROPERTY,4L,null,1,2,"createdAt,desc"));
    }
    @Test void databaseFailureDoesNotLeakSql() {
        when(transactions.detail(1L)).thenThrow(new CannotAcquireLockException("SQL table secret"));
        var failure=assertThrows(ResourceConflictException.class,()->service.detail(1L));assertFalse(failure.getMessage().contains("secret"));
    }
}
