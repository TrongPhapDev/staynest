package vn.staynest.feature.stats;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import vn.staynest.exception.*;
import vn.staynest.feature.booking.*;
import vn.staynest.feature.user.User;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminStatsTest {
    final Instant start=Instant.parse("2026-10-01T00:00:00Z"),end=start.plus(Duration.ofDays(30));
    @Test void parsesOffsetsIntoUtcAndAllowsExactly366Days() {
        assertEquals(start,AdminStatsQuery.parse("2026-10-01T07:00:00+07:00",end.toString()).from());assertEquals(Duration.ofDays(366),Duration.between(new AdminStatsQuery(start,start.plus(Duration.ofDays(366))).from(),start.plus(Duration.ofDays(366))));
    }
    @Test void rejectsMissingTimezoneDatesAndMalformedValues() {
        for(String value:new String[]{null,"","2026-10-01","2026-10-01T00:00:00","garbage"}) {assertThrows(InvalidRequestException.class,()->AdminStatsQuery.parse(value,end.toString()));}
    }
    @Test void rejectsEqualReversedTooLongSubMicrosecondAndOutOfDatabaseRange() {
        for(Instant upper:List.of(start,start.minusSeconds(1),start.plus(Duration.ofDays(366)).plusSeconds(1),end.plusNanos(1))) {assertThrows(InvalidRequestException.class,()->new AdminStatsQuery(start,upper));}
        assertThrows(InvalidRequestException.class,()->AdminStatsQuery.parse("0999-12-31T00:00:00Z","1000-01-01T00:00:00Z"));assertThrows(InvalidRequestException.class,()->AdminStatsQuery.parse("9999-12-31T00:00:00Z","+10000-01-01T00:00:00Z"));
    }
    @Test void invalidInputStopsBeforeTransactions() {var tx=mock(AdminStatsTransactions.class);assertThrows(InvalidRequestException.class,()->new AdminStatsService(tx).report(start.toString(),start.toString()));verifyNoInteractions(tx);}
    @Test void facadeReturnsResultAndScrubsInfrastructureFailure() {
        var tx=mock(AdminStatsTransactions.class);var response=new AdminStatsResponse(start,end,start,"VND",Map.of(),BigDecimal.ZERO,BigDecimal.TEN,BigDecimal.TEN.negate());when(tx.report(any())).thenReturn(response);assertSame(response,new AdminStatsService(tx).report(start.toString(),end.toString()));
        when(tx.report(any())).thenThrow(new DataAccessResourceFailureException("private SQL"));assertFalse(assertThrows(ResourceConflictException.class,()->new AdminStatsService(tx).report(start.toString(),end.toString())).getMessage().contains("SQL"));
    }
    @Test void responseDefensivelyCopiesCountsAndDoesNotClampNegativeCashflow() {
        var counts=new EnumMap<Booking.BookingStatus,Long>(Booking.BookingStatus.class);counts.put(Booking.BookingStatus.PENDING,1L);var response=new AdminStatsResponse(start,end,start,"VND",counts,BigDecimal.ZERO,BigDecimal.TEN,BigDecimal.TEN.negate());counts.clear();assertEquals(1L,response.bookingCountByStatus().get(Booking.BookingStatus.PENDING));assertThrows(UnsupportedOperationException.class,()->response.bookingCountByStatus().clear());assertEquals(BigDecimal.TEN.negate(),response.netCollected());
    }
    @Test void transactionChecksCurrentDatabaseAdminBeforeAggregationAndDoesNotRequestWriteLock() {
        var access=mock(BookingReadAccess.class);var queries=mock(AdminStatsRepository.class);var user=new User();user.setRole(User.UserRole.PARTNER);when(access.actor(false)).thenReturn(user);
        var tx=new AdminStatsTransactions(access,queries,Clock.fixed(start,ZoneOffset.UTC));assertThrows(org.springframework.security.access.AccessDeniedException.class,()->tx.report(new AdminStatsQuery(start,end)));verifyNoInteractions(queries);
        user.setRole(User.UserRole.ADMIN);tx.report(new AdminStatsQuery(start,end));verify(queries).aggregate(new AdminStatsQuery(start,end),start);verify(access,never()).actor(true);
    }
}
