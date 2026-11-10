package vn.staynest.feature.payment.web;

import jakarta.servlet.http.HttpServletRequest;
import vn.staynest.security.ApiPaths;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;
import vn.staynest.exception.*;
import vn.staynest.feature.payment.*;
import vn.staynest.feature.payment.gateway.VnpayGateway;

@RestController
@ConditionalOnProperty(name = "app.payment.vnpay.enabled", havingValue = "true")
public class VnpayCallbackController {
    private final VnpayGateway gateway;
    private final PaymentResultTransactions results;
    private final PaymentRepository payments;

    public VnpayCallbackController(VnpayGateway gateway, PaymentResultTransactions results, PaymentRepository payments) {
        this.gateway = gateway;
        this.results = results;
        this.payments = payments;
    }

    @GetMapping(ApiPaths.VNPAY_IPN)
    public Map<String, String> ipn(HttpServletRequest request) {
        VerifiedPaymentResult verified;
        try {
            verified = gateway.verify(request.getParameterMap());
        } catch (IllegalArgumentException | InvalidRequestException ex) {
            return ack("97", "Invalid signature or fields");
        }
        try {
            var payment = payments.findByRequestRef(verified.requestRef());
            if (payment.isEmpty()) return ack("01", "Order not found");
            if (payment.get().getAmount().compareTo(verified.amount()) != 0) return ack("04", "Invalid amount");
            var decision = results.apply(verified);
            return decision == PaymentResultTransactions.Decision.REPLAY ? ack("02", "Order already confirmed")
                    : ack("00", "Confirm Success");
        } catch (ResourceNotFoundException ex) {
            return ack("01", "Order not found");
        } catch (RuntimeException ex) {
            org.slf4j.LoggerFactory.getLogger(getClass()).error("VNPAY IPN processing failed", ex);
            return ack("99", "Processing error");
        }
    }

    private Map<String, String> ack(String code, String message) {
        return Map.of("RspCode", code, "Message", message);
    }
}
