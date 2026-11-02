package vn.staynest.feature.payment.gateway;

import vn.staynest.feature.payment.*;

import java.math.BigDecimal;

public interface RefundGateway {
    Payment.PaymentMethod method();

    Result refund(Request request);

    record Request(Long paymentId, Long bookingId, Payment.PaymentMethod method, String transactionRef,
            String refundRef, BigDecimal amount, String currency) {
    }

    enum Outcome {
        CONFIRMED, REJECTED, UNKNOWN
    }

    record Result(Outcome outcome, String refundRef, String transactionRef, BigDecimal amount, String currency) {
        public static Result unknown() {
            return new Result(Outcome.UNKNOWN, null, null, null, null);
        }

        public Result verifiedFor(Request request) {
            if (outcome == null || outcome == Outcome.UNKNOWN || request == null || amount == null
                    || amount.compareTo(request.amount()) != 0 || !request.refundRef().equals(refundRef)
                    || !request.transactionRef().equals(transactionRef) || !request.currency().equals(currency)) {
                return unknown();
            }
            return this;
        }
    }
}
