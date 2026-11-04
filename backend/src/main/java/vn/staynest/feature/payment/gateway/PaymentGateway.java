package vn.staynest.feature.payment.gateway;

import vn.staynest.feature.payment.*;

import java.math.BigDecimal;
import java.time.Instant;

public interface PaymentGateway {
    Payment.PaymentMethod method();

    Result initiate(Request request);

    record Request(Long paymentId, Long bookingId, String requestRef, BigDecimal amount, String currency,
            Instant expiresAt) {
    }

    enum Outcome {
        READY, REJECTED, UNKNOWN
    }

    record Result(Outcome outcome, String paymentUrl) {
        public static Result unknown() {
            return new Result(Outcome.UNKNOWN, null);
        }

        public Result sanitized() {
            if (outcome == Outcome.REJECTED) {
                return new Result(outcome, null);
            }
            if (outcome != Outcome.READY || paymentUrl == null || paymentUrl.length() > 2000) {
                return unknown();
            }
            try {
                var uri = java.net.URI.create(paymentUrl);
                if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getRawUserInfo() != null
                        || uri.getRawFragment() != null) {
                    return unknown();
                }
                return this;
            } catch (IllegalArgumentException ex) {
                return unknown();
            }
        }
    }
}
