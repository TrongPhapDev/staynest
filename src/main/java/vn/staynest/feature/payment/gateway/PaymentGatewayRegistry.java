package vn.staynest.feature.payment.gateway;

import vn.staynest.feature.payment.*;

import java.util.*;
import org.springframework.stereotype.Component;

@Component
public class PaymentGatewayRegistry {
    private final Map<Payment.PaymentMethod, PaymentGateway> gateways = new EnumMap<>(Payment.PaymentMethod.class);

    public PaymentGatewayRegistry(List<PaymentGateway> adapters) {
        for (var adapter : adapters) {
            if (adapter.method() == null || gateways.putIfAbsent(adapter.method(), adapter) != null) {
                throw new IllegalStateException("Duplicate/invalid payment adapter");
            }
        }
    }

    public Optional<PaymentGateway> find(Payment.PaymentMethod method) {
        return Optional.ofNullable(gateways.get(method));
    }
}
