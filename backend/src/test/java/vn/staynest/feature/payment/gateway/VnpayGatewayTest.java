package vn.staynest.feature.payment.gateway;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.junit.jupiter.api.Assertions.*;
import vn.staynest.feature.payment.*;

@ExtendWith(MockitoExtension.class)
class VnpayGatewayTest {
    private final Instant now = Instant.parse("2026-11-02T08:00:00Z");
    private final VnpayGateway gateway = new VnpayGateway("TESTCODE", "sandbox-test-secret-only",
            "http://localhost:3001/payment/return", Clock.fixed(now, ZoneOffset.UTC));

    private Map<String, String[]> callback(String amount) {
        var fields = new TreeMap<String, String>();
        fields.put("vnp_TmnCode", "TESTCODE");
        fields.put("vnp_TxnRef", "test-ref");
        fields.put("vnp_Amount", amount);
        fields.put("vnp_ResponseCode", "00");
        fields.put("vnp_TransactionStatus", "00");
        fields.put("vnp_TransactionNo", "12345678");
        var signature = gateway.sign(VnpayGateway.canonical(fields));
        var params = new HashMap<String, String[]>();
        fields.forEach((key, value) -> params.put(key, new String[] {value}));
        params.put("vnp_SecureHash", new String[] {signature});
        return params;
    }

    @Test void createsSandboxUrlFromCommittedAmountWithVietnamTimeAndExpiry() {
        var result = gateway.initiate(new PaymentGateway.Request(1L, 2L, "ref", new BigDecimal("450000"), "VND", now.plusSeconds(900)));
        assertEquals(PaymentGateway.Outcome.READY, result.sanitized().outcome());
        assertTrue(result.paymentUrl().startsWith("https://sandbox.vnpayment.vn/paymentv2/vpcpay.html?"));
        assertTrue(result.paymentUrl().contains("vnp_Amount=45000000"));
        assertTrue(result.paymentUrl().contains("vnp_CreateDate=20261102150000"));
        assertTrue(result.paymentUrl().contains("vnp_ExpireDate=20261102151500"));
        assertTrue(result.paymentUrl().contains("bookingId%3D2"));
    }

    @Test void verifiesAmountAndSuccessOnlyWhenBothCodesSucceed() {
        var result = gateway.verify(callback("45000000"));
        assertEquals(new BigDecimal("450000.00"), result.amount());
        assertEquals(VerifiedPaymentResult.Outcome.SUCCESS, result.outcome());
        assertEquals("12345678", result.transactionRef());
    }

    @Test void rejectsTamperingDuplicatesAndUnsignedPayload() {
        var changed = callback("45000000");
        changed.put("vnp_Amount", new String[] {"100"});
        assertThrows(IllegalArgumentException.class, () -> gateway.verify(changed));
        var duplicate = callback("45000000");
        duplicate.put("vnp_TxnRef", new String[] {"test-ref", "other"});
        assertThrows(IllegalArgumentException.class, () -> gateway.verify(duplicate));
        assertThrows(IllegalArgumentException.class, () -> gateway.verify(Map.of()));
    }

    @Test void canonicalUsesEncodedSortedFieldsAndOmitsEmptyValues() {
        assertEquals("a=hello+world&b=%2F", VnpayGateway.canonical(Map.of("b", "/", "a", "hello world", "empty", "")));
    }

    @Test void rejectsExpiredAttemptWithoutReturningUrl() {
        assertEquals(PaymentGateway.Outcome.REJECTED, gateway.initiate(new PaymentGateway.Request(1L, 2L, "ref",
                BigDecimal.TEN, "VND", now)).outcome());
    }
}
