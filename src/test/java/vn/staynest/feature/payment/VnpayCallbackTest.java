package vn.staynest.feature.payment;

import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.staynest.feature.payment.gateway.VnpayGateway;
import vn.staynest.feature.payment.web.VnpayCallbackController;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class VnpayCallbackTest {
    @Test void rejectsUnverifiedInputBeforeAnyDatabaseCall() {
        var gateway = mock(VnpayGateway.class);
        var results = mock(PaymentResultTransactions.class);
        var payments = mock(PaymentRepository.class);
        var request = mock(HttpServletRequest.class);
        when(request.getParameterMap()).thenReturn(Map.of());
        when(gateway.verify(Map.of())).thenThrow(new IllegalArgumentException());
        assertEquals("97", new VnpayCallbackController(gateway, results, payments).ipn(request).get("RspCode"));
        verifyNoInteractions(results, payments);
    }

    @Test void acknowledgesMissingAmountMismatchAndCommittedReplay() {
        var gateway = mock(VnpayGateway.class);
        var results = mock(PaymentResultTransactions.class);
        var payments = mock(PaymentRepository.class);
        var request = mock(HttpServletRequest.class);
        when(request.getParameterMap()).thenReturn(Map.of());
        var verified = new VerifiedPaymentResult("ref", Payment.PaymentMethod.VNPAY, BigDecimal.TEN, "VND",
                VerifiedPaymentResult.Outcome.SUCCESS, "123");
        when(gateway.verify(Map.of())).thenReturn(verified);
        var controller = new VnpayCallbackController(gateway, results, payments);
        when(payments.findByRequestRef("ref")).thenReturn(Optional.empty());
        assertEquals("01", controller.ipn(request).get("RspCode"));
        var payment = mock(Payment.class);
        when(payments.findByRequestRef("ref")).thenReturn(Optional.of(payment));
        when(payment.getAmount()).thenReturn(BigDecimal.ONE);
        assertEquals("04", controller.ipn(request).get("RspCode"));
        verifyNoInteractions(results);
        when(payment.getAmount()).thenReturn(BigDecimal.TEN);
        when(results.apply(verified)).thenReturn(PaymentResultTransactions.Decision.CONFIRMED,
                PaymentResultTransactions.Decision.REPLAY);
        assertEquals("00", controller.ipn(request).get("RspCode"));
        assertEquals("02", controller.ipn(request).get("RspCode"));
    }
}
