package vn.staynest.feature.booking;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
@Transactional(propagation = Propagation.NOT_SUPPORTED)
public class BookingExpiryWorker {
    private static final Logger log = LoggerFactory.getLogger(BookingExpiryWorker.class);

    public record BatchResult(int scanned, int expired, int failed) {
    }

    private final BookingExpiryTransactions transactions;

    public BookingExpiryWorker(BookingExpiryTransactions transactions) {
        this.transactions = transactions;
    }

    public BatchResult runBatch(int limit) {
        if (limit < 1 || limit > 200) {
            throw new IllegalArgumentException("Expiry batch must be 1..200");
        }
        var ids = transactions.candidates(limit);
        int expired = 0, failed = 0;
        for (Long id : ids) {
            try {
                if (transactions.expire(id)) {
                    expired++;
                }
            } catch (RuntimeException ex) {
                failed++;

                log.error("Booking expiry failed for booking {}; next tick will retry", id, ex);
            }
        }
        return new BatchResult(ids.size(), expired, failed);
    }
}
