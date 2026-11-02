package vn.staynest.feature.payment.gateway;

import vn.staynest.feature.payment.*;

import java.util.*;
import org.springframework.stereotype.Component;

@Component
public class RefundGatewayRegistry {
    private final Map<Payment.PaymentMethod, RefundGateway> adapters = new EnumMap<>(Payment.PaymentMethod.class);

    public RefundGatewayRegistry(List<RefundGateway> gateways) {
        for (var gateway : gateways) {
            if (gateway.method() == null || adapters.putIfAbsent(gateway.method(), gateway) != null) {
                throw new IllegalStateException("Duplicate/invalid refund adapter");
            }
        }
    }

    public Set<Payment.PaymentMethod> methods() {
        return Set.copyOf(adapters.keySet());
    }

    public Optional<RefundGateway> find(Payment.PaymentMethod method) {
        return Optional.ofNullable(adapters.get(method));
    }
}
