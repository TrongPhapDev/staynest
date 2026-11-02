package vn.staynest.feature.payment;

import vn.staynest.feature.payment.gateway.RefundGatewayRegistry;

import org.slf4j.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
@Transactional(propagation = Propagation.NOT_SUPPORTED)
public class RefundDispatchWorker {
    public record BatchResult(int scanned, int dispatched, int refunded, int pending, int rejected, int skipped,
            int errors) {
    }

    private static final Logger log = LoggerFactory.getLogger(RefundDispatchWorker.class);
    private final RefundTransactions transactions;
    private final RefundService refunds;
    private final RefundGatewayRegistry gateways;

    public RefundDispatchWorker(RefundTransactions transactions, RefundService refunds,
            RefundGatewayRegistry gateways) {
        this.transactions = transactions;
        this.refunds = refunds;
        this.gateways = gateways;
    }

    public BatchResult runBatch(int limit) {
        if (limit < 1 || limit > 200) {
            throw new IllegalArgumentException("Refund batch must be 1..200");
        }
        var methods = gateways.methods();
        if (methods.isEmpty()) {
            return new BatchResult(0, 0, 0, 0, 0, 0, 0);
        }
        var ids = transactions.candidates(methods, limit);
        int dispatched = 0, refunded = 0, pending = 0, rejected = 0, skipped = 0, errors = 0;
        for (Long id : ids) {
            try {
                var result = refunds.processDue(id);
                if (result == null) {
                    skipped++;
                    continue;
                }
                dispatched++;
                switch (result.response().paymentStatus()) {
                    case REFUNDED -> refunded++;
                    case REFUND_FAILED -> rejected++;
                    default -> pending++;
                }
            } catch (RuntimeException ex) {
                errors++;
                log.warn("Refund background dispatch failed for payment {}; other candidates continue", id);
                try {
                    transactions.deferFailure(id);
                } catch (RuntimeException defer) {
                    log.warn("Could not defer refund payment {}; requires investigation", id);
                }
            }
        }
        return new BatchResult(ids.size(), dispatched, refunded, pending, rejected, skipped, errors);
    }
}
