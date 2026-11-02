package vn.staynest.feature.payment;

import vn.staynest.feature.payment.gateway.RefundGateway;
import vn.staynest.feature.payment.gateway.RefundGatewayRegistry;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import vn.staynest.exception.*;
import vn.staynest.feature.payment.dto.RefundProgressResponse;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RefundServiceTest {
    final RefundTransactions transactions=mock(RefundTransactions.class);
    final RefundGateway gateway=mock(RefundGateway.class);
    final RefundGateway.Request request=new RefundGateway.Request(2L,1L,Payment.PaymentMethod.VNPAY,"tx","stable-ref",BigDecimal.TEN,"VND");
    RefundService service() {when(gateway.method()).thenReturn(Payment.PaymentMethod.VNPAY);return new RefundService(transactions,new RefundGatewayRegistry(List.of(gateway)));}
    RefundProgressResponse response(Payment.PaymentStatus status) {return new RefundProgressResponse(2L,1L,status,BigDecimal.TEN,"VND",status==Payment.PaymentStatus.REFUNDED?Instant.now():null);}
    RefundGateway.Result result(RefundGateway.Outcome outcome) {return new RefundGateway.Result(outcome,"stable-ref","tx",BigDecimal.TEN,"VND");}
    void prepare() {when(transactions.prepare(eq(2L),anySet())).thenReturn(new RefundTransactions.Prepared(response(Payment.PaymentStatus.REFUND_PENDING),request));}
    @Test void prepareCompletesBeforeIoAndRecordingUsesSameIdentity() {
        var service=service();prepare();when(gateway.refund(request)).thenReturn(result(RefundGateway.Outcome.CONFIRMED));when(transactions.record(eq(request),any())).thenReturn(response(Payment.PaymentStatus.REFUNDED));
        assertEquals(200,service.process(2L).httpStatus());var order=inOrder(transactions,gateway);order.verify(transactions).prepare(eq(2L),anySet());order.verify(gateway).refund(request);order.verify(transactions).record(request,result(RefundGateway.Outcome.CONFIRMED));
    }
    @Test void refundedReplayDoesNotCallProviderOrRecordAgain() {
        var service=service();when(transactions.prepare(eq(2L),anySet())).thenReturn(new RefundTransactions.Prepared(response(Payment.PaymentStatus.REFUNDED),null));
        assertEquals(200,service.process(2L).httpStatus());verify(gateway,never()).refund(any());verify(transactions,never()).record(any(),any());
    }
    @Test void timeoutIsUnknownAndPending202InsteadOfDefinitiveFailure() {
        var service=service();prepare();when(gateway.refund(request)).thenThrow(new IllegalStateException("timeout"));when(transactions.record(eq(request),any())).thenReturn(response(Payment.PaymentStatus.REFUND_PENDING));
        assertEquals(202,service.process(2L).httpStatus());verify(transactions).record(request,RefundGateway.Result.unknown());
    }
    @Test void wrongEchoIsUnknownAndCannotMarkRefunded() {
        var service=service();prepare();when(gateway.refund(request)).thenReturn(new RefundGateway.Result(RefundGateway.Outcome.CONFIRMED,"wrong","tx",BigDecimal.TEN,"VND"));when(transactions.record(eq(request),any())).thenReturn(response(Payment.PaymentStatus.REFUND_PENDING));
        assertEquals(202,service.process(2L).httpStatus());verify(transactions).record(request,RefundGateway.Result.unknown());
    }
    @Test void definitiveRejectionReturnsFailedProgressNotSuccessfulRefund() {
        var service=service();prepare();when(gateway.refund(request)).thenReturn(result(RefundGateway.Outcome.REJECTED));when(transactions.record(eq(request),any())).thenReturn(response(Payment.PaymentStatus.REFUND_FAILED));
        assertEquals(Payment.PaymentStatus.REFUND_FAILED,service.process(2L).response().paymentStatus());
    }
    @Test void failureSavingConfirmedResultReturns202WithCommittedPendingSnapshot() {
        var service=service();prepare();when(gateway.refund(request)).thenReturn(result(RefundGateway.Outcome.CONFIRMED));when(transactions.record(eq(request),any())).thenThrow(new DataIntegrityViolationException("private SQL"));
        var result=service.process(2L);assertEquals(202,result.httpStatus());assertEquals(Payment.PaymentStatus.REFUND_PENDING,result.response().paymentStatus());assertNull(result.response().refundedAt());
    }
    @Test void prepareFailureStopsBeforeProviderAndUnavailableStaysExplicit() {
        var service=service();when(transactions.prepare(eq(2L),anySet())).thenThrow(new DataIntegrityViolationException("private SQL"));
        assertFalse(assertThrows(ResourceConflictException.class,()->service.process(2L)).getMessage().contains("SQL"));verify(gateway,never()).refund(any());
        when(transactions.prepare(eq(2L),anySet())).thenThrow(new PaymentUnavailableException());assertThrows(PaymentUnavailableException.class,()->service.process(2L));
    }
    @Test void registryIsEmptyByDefaultAndRejectsDuplicateAdapters() {
        assertTrue(new RefundGatewayRegistry(List.of()).methods().isEmpty());when(gateway.method()).thenReturn(Payment.PaymentMethod.VNPAY);
        assertThrows(IllegalStateException.class,()->new RefundGatewayRegistry(List.of(gateway,gateway)));
    }
    @Test void allMismatchedReceiptFieldsAndNullOutcomesRemainUnknown() {
        for(var result:List.of(new RefundGateway.Result(null,"stable-ref","tx",BigDecimal.TEN,"VND"),new RefundGateway.Result(RefundGateway.Outcome.CONFIRMED,"stable-ref","other",BigDecimal.TEN,"VND"),
                new RefundGateway.Result(RefundGateway.Outcome.CONFIRMED,"stable-ref","tx",BigDecimal.ONE,"VND"),new RefundGateway.Result(RefundGateway.Outcome.CONFIRMED,"stable-ref","tx",BigDecimal.TEN,"USD"))) {
            assertEquals(RefundGateway.Outcome.UNKNOWN,result.verifiedFor(request).outcome());
        }
    }
    @Test void adminRetryUsesAuthorizedPreparationInsteadOfInternalProcessPreparation() {
        var service=service();when(transactions.prepareAdminRetry(eq(2L),anySet())).thenReturn(new RefundTransactions.Prepared(response(Payment.PaymentStatus.REFUND_PENDING),request));
        when(gateway.refund(request)).thenReturn(result(RefundGateway.Outcome.CONFIRMED));when(transactions.record(eq(request),any())).thenReturn(response(Payment.PaymentStatus.REFUNDED));
        assertEquals(200,service.retryAsAdmin(2L).httpStatus());verify(transactions).prepareAdminRetry(eq(2L),anySet());verify(transactions,never()).prepare(any(),anySet());
    }
    @Test void invalidAdminRetryIdStopsBeforePreparationAndStateConflictStopsBeforeIo() {
        var service=service();for(Long id:new Long[]{null,0L,-1L}) {assertThrows(InvalidRequestException.class,()->service.retryAsAdmin(id));}verifyNoInteractions(transactions);
        when(transactions.prepareAdminRetry(eq(2L),anySet())).thenThrow(new ResourceConflictException("state"));assertThrows(ResourceConflictException.class,()->service.retryAsAdmin(2L));verify(gateway,never()).refund(any());
    }
    @Test void adminPreparationDatabaseFailureIsSafeConflictWithoutIo() {
        var service=service();when(transactions.prepareAdminRetry(eq(2L),anySet())).thenThrow(new DataIntegrityViolationException("private SQL"));
        assertFalse(assertThrows(ResourceConflictException.class,()->service.retryAsAdmin(2L)).getMessage().contains("SQL"));verify(gateway,never()).refund(any());
    }
}
