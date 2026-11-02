package vn.staynest.feature.payment;

import vn.staynest.feature.payment.gateway.RefundGateway;
import vn.staynest.feature.payment.gateway.RefundGatewayRegistry;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;
import vn.staynest.feature.payment.dto.RefundProgressResponse;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RefundDispatchWorkerTest {
    final RefundTransactions transactions=mock(RefundTransactions.class);
    final RefundService service=mock(RefundService.class);
    RefundDispatchWorker worker() {var gateway=mock(RefundGateway.class);when(gateway.method()).thenReturn(Payment.PaymentMethod.VNPAY);return new RefundDispatchWorker(transactions,service,new RefundGatewayRegistry(List.of(gateway)));}
    RefundService.Result progress(Payment.PaymentStatus status) {return new RefundService.Result(status==Payment.PaymentStatus.REFUND_PENDING?202:200,new RefundProgressResponse(1L,2L,status,BigDecimal.TEN,"VND",null));}
    @Test void emptyCapabilitySkipsDatabaseEntirely() {
        assertEquals(0,new RefundDispatchWorker(transactions,service,new RefundGatewayRegistry(List.of())).runBatch(20).scanned());verifyNoInteractions(transactions,service);
    }
    @Test void oneCandidateErrorIsDeferredAndDoesNotStopOtherCandidates() {
        var worker=worker();when(transactions.candidates(anySet(),eq(3))).thenReturn(List.of(1L,2L,3L));when(service.processDue(1L)).thenThrow(new IllegalStateException("corrupt fixture"));
        when(service.processDue(2L)).thenReturn(progress(Payment.PaymentStatus.REFUNDED));when(service.processDue(3L)).thenReturn(progress(Payment.PaymentStatus.REFUND_PENDING));
        var result=worker.runBatch(3);assertEquals(new RefundDispatchWorker.BatchResult(3,2,1,1,0,0,1),result);verify(transactions).deferFailure(1L);verify(service).processDue(3L);
    }
    @Test void staleCandidateIsSkippedAndRejectedOutcomeIsNotAutomaticallyRetriedInLoop() {
        var worker=worker();when(transactions.candidates(anySet(),eq(2))).thenReturn(List.of(1L,2L));when(service.processDue(1L)).thenReturn(null);when(service.processDue(2L)).thenReturn(progress(Payment.PaymentStatus.REFUND_FAILED));
        assertEquals(new RefundDispatchWorker.BatchResult(2,1,0,0,1,1,0),worker.runBatch(2));verify(service,times(1)).processDue(2L);
    }
    @Test void invalidBatchStopsBeforeQuery() {
        var worker=worker();assertThrows(IllegalArgumentException.class,()->worker.runBatch(0));assertThrows(IllegalArgumentException.class,()->worker.runBatch(201));verifyNoInteractions(transactions,service);
    }
    @Test void backoffDoublesCapsAndHandlesLargeAttemptWithoutOverflow() {
        var policy=new RefundBackoff(60,3600);var now=Instant.parse("2026-10-30T00:00:00Z");assertEquals(now.plusSeconds(60),policy.next(now,1));assertEquals(now.plusSeconds(120),policy.next(now,2));
        assertEquals(now.plusSeconds(3600),policy.next(now,20));assertEquals(now.plusSeconds(3600),policy.next(now,Integer.MAX_VALUE));assertThrows(IllegalArgumentException.class,()->policy.next(now,0));
    }
    @Test void invalidBackoffConfigurationIsRejected() {
        assertThrows(IllegalArgumentException.class,()->new RefundBackoff(0,60));assertThrows(IllegalArgumentException.class,()->new RefundBackoff(60,30));assertThrows(IllegalArgumentException.class,()->new RefundBackoff(60,86401));
    }
}
