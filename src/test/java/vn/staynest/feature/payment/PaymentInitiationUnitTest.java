package vn.staynest.feature.payment;

import vn.staynest.feature.payment.gateway.PaymentGateway;
import vn.staynest.feature.payment.gateway.PaymentGatewayRegistry;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.dao.*;
import vn.staynest.exception.*;
import vn.staynest.feature.payment.dto.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PaymentInitiationUnitTest {
    final PaymentInitiationTransactions transactions = mock(PaymentInitiationTransactions.class);
    final PaymentGateway gateway = mock(PaymentGateway.class);
    final InitiatePaymentRequest input = new InitiatePaymentRequest(1L, Payment.PaymentMethod.VNPAY);

    PaymentInitiationService service() {
        when(gateway.method()).thenReturn(Payment.PaymentMethod.VNPAY);
        return new PaymentInitiationService(transactions, new PaymentGatewayRegistry(List.of(gateway)));
    }

    PaymentInitiationResponse response(String url, Payment.PaymentStatus status) {
        return new PaymentInitiationResponse(2L, 1L, "server-reference", BigDecimal.TEN, "VND", status, url,
                Instant.parse("2026-11-01T00:15:00Z"));
    }

    PaymentInitiationTransactions.Prepared prepared(boolean created, boolean call, String url) {
        return new PaymentInitiationTransactions.Prepared(response(url, Payment.PaymentStatus.PENDING), created, call,
                null, null);
    }

    void ready() {
        when(transactions.prepare(any(), eq(true))).thenReturn(prepared(true, true, null));
        when(gateway.initiate(any())).thenReturn(
                new PaymentGateway.Result(PaymentGateway.Outcome.READY, "https://pay.example.invalid/checkout"));
        when(transactions.record(any(), any()))
                .thenReturn(prepared(false, false, "https://pay.example.invalid/checkout"));
    }

    @Test
    void newAttemptCommitsBeforeExternalCallAndThenRecordsResult() {
        var service = service();
        ready();
        assertEquals(201, service.initiate(input, "key").httpStatus());
        var order = inOrder(transactions, gateway);
        order.verify(transactions).prepare(any(), eq(true));
        order.verify(gateway)
                .initiate(argThat(r -> r.requestRef().equals("server-reference") && r.amount().equals(BigDecimal.TEN)));
        order.verify(transactions).record(any(), any());
    }

    @Test
    void cachedReplayReturns200WithoutExternalCall() {
        var service = service();
        when(transactions.prepare(any(), eq(true)))
                .thenReturn(prepared(false, false, "https://pay.example.invalid/checkout"));
        assertEquals(200, service.initiate(input, "key").httpStatus());
        verify(gateway, never()).initiate(any());
        verify(transactions, never()).record(any(), any());
    }

    @Test
    void timeoutRemainsPending202WithOriginalReference() {
        var service = service();
        when(transactions.prepare(any(), eq(true))).thenReturn(prepared(true, true, null));
        when(gateway.initiate(any())).thenThrow(new IllegalStateException("network outcome unknown"));
        when(transactions.record(any(), any())).thenReturn(prepared(false, false, null));
        var result = service.initiate(input, "key");
        assertEquals(202, result.httpStatus());
        assertEquals("server-reference", result.response().requestRef());
        assertEquals(Payment.PaymentStatus.PENDING, result.response().paymentStatus());
        verify(transactions).record(any(), eq(PaymentGateway.Result.unknown()));
    }

    @Test
    void resultPersistenceFailureReturns202WithoutExposingUncommittedUrl() {
        var service = service();
        ready();
        when(transactions.record(any(), any())).thenThrow(new DataIntegrityViolationException("private SQL"));
        var result = service.initiate(input, "key");
        assertEquals(202, result.httpStatus());
        assertNull(result.response().paymentUrl());
        assertEquals("server-reference", result.response().requestRef());
    }

    @Test
    void duplicateWriteRetriesPrepareInNewProxyTransactionBeforeIo() {
        var service = service();
        ready();
        when(transactions.prepare(any(), eq(true))).thenThrow(new DataIntegrityViolationException("unique race"))
                .thenReturn(prepared(false, true, null));
        assertEquals(200, service.initiate(input, "key").httpStatus());
        verify(transactions, times(2)).prepare(any(), eq(true));
        verify(gateway).initiate(any());
    }

    @Test
    void rejectionAndActiveConflictNeverCallGateway() {
        var service = service();
        when(transactions.prepare(any(), eq(true))).thenReturn(new PaymentInitiationTransactions.Prepared(null, false,
                false, PaymentInitiationTransactions.Rejection.STATE, null));
        assertThrows(ResourceConflictException.class, () -> service.initiate(input, "key"));
        when(transactions.prepare(any(), eq(true))).thenReturn(new PaymentInitiationTransactions.Prepared(null, false,
                false, PaymentInitiationTransactions.Rejection.ACTIVE, 9L));
        assertEquals(9L, assertThrows(ActivePaymentConflictException.class, () -> service.initiate(input, "key"))
                .getActivePaymentId());
        verify(gateway, never()).initiate(any());
    }

    @Test
    void unavailableAdapterIsExplicit503DecisionNotFakePendingResponse() {
        var service = new PaymentInitiationService(transactions, new PaymentGatewayRegistry(List.of()));
        when(transactions.prepare(any(), eq(false))).thenReturn(new PaymentInitiationTransactions.Prepared(null, false,
                false, PaymentInitiationTransactions.Rejection.UNAVAILABLE, null));
        assertThrows(PaymentUnavailableException.class, () -> service.initiate(input, "key"));
        verify(transactions, never()).record(any(), any());
    }

    @Test
    void invalidCommandStopsBeforeDatabaseAndDatabaseFailureIsSafeConflict() {
        var service = service();
        assertThrows(InvalidRequestException.class, () -> service.initiate(input, " "));
        verifyNoInteractions(transactions);
        when(transactions.prepare(any(), eq(true))).thenThrow(new CannotAcquireLockException("SQL secret"));
        assertFalse(assertThrows(ResourceConflictException.class, () -> service.initiate(input, "key")).getMessage()
                .contains("SQL"));
        verify(gateway, never()).initiate(any());
    }

    @Test
    void unsafeGatewayUrlIsTreatedAsUnknownAndNeverPersisted() {
        var service = service();
        when(transactions.prepare(any(), eq(true))).thenReturn(prepared(true, true, null));
        when(gateway.initiate(any()))
                .thenReturn(new PaymentGateway.Result(PaymentGateway.Outcome.READY, "javascript:alert(1)"));
        when(transactions.record(any(), any())).thenReturn(prepared(false, false, null));
        assertEquals(202, service.initiate(input, "key").httpStatus());
        verify(transactions).record(any(), eq(PaymentGateway.Result.unknown()));
    }

    @Test
    void registryRejectsDuplicatesAndUrlValidationRequiresSafeHttps() {
        when(gateway.method()).thenReturn(Payment.PaymentMethod.VNPAY);
        assertThrows(IllegalStateException.class, () -> new PaymentGatewayRegistry(List.of(gateway, gateway)));
        for (String url : List.of("http://pay.example/x", "https://user:pass@pay.example/x",
                "https://pay.example/x#secret", "bad", "https://" + "a".repeat(2000))) {
            assertEquals(PaymentGateway.Outcome.UNKNOWN,
                    new PaymentGateway.Result(PaymentGateway.Outcome.READY, url).sanitized().outcome());
        }
        assertEquals(PaymentGateway.Outcome.READY,
                new PaymentGateway.Result(PaymentGateway.Outcome.READY, "https://pay.example/x?ref=1").sanitized()
                        .outcome());
    }
}
