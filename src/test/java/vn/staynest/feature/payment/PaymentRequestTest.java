package vn.staynest.feature.payment;

import org.junit.jupiter.api.Test;
import jakarta.validation.Validation;
import tools.jackson.databind.json.JsonMapper;
import vn.staynest.feature.payment.dto.InitiatePaymentRequest;
import static org.junit.jupiter.api.Assertions.*;

class PaymentRequestTest {
    final JsonMapper json = JsonMapper.builder().build();

    @Test
    void strictJsonRejectsClientMoneyStateAndUnknownMethod() {
        assertEquals(new InitiatePaymentRequest(1L, Payment.PaymentMethod.VNPAY),
                json.readValue("{\"bookingId\":1,\"paymentMethod\":\"VNPAY\"}", InitiatePaymentRequest.class));
        for (String extra : new String[] { "\"amount\":1", "\"userId\":2", "\"paymentStatus\":\"SUCCESS\"",
                "\"requestRef\":\"client\"" }) {
            assertThrows(Exception.class,
                    () -> json.readValue("{\"bookingId\":1,\"paymentMethod\":\"VNPAY\"," + extra + "}",
                            InitiatePaymentRequest.class));
        }
        assertThrows(Exception.class,
                () -> json.readValue("{\"bookingId\":1,\"paymentMethod\":\"UNKNOWN\"}", InitiatePaymentRequest.class));
    }

    @Test
    void beanValidationRequiresPositiveIdAndMethodWhileKnownEnumsAreOnlySchemaVocabulary() {
        try (var validation = Validation.buildDefaultValidatorFactory()) {
            var validator = validation.getValidator();
            for (Long id : new Long[] { null, 0L, -1L }) {
                assertFalse(validator.validate(new InitiatePaymentRequest(id, Payment.PaymentMethod.VNPAY)).isEmpty());
            }
            assertFalse(validator.validate(new InitiatePaymentRequest(1L, null)).isEmpty());
            for (var method : Payment.PaymentMethod.values()) {
                assertTrue(validator.validate(new InitiatePaymentRequest(1L, method)).isEmpty());
            }
        }
    }
}
