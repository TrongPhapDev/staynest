package vn.staynest.feature.payment;

import vn.staynest.feature.payment.gateway.RefundGateway;
import vn.staynest.feature.payment.gateway.RefundGatewayRegistry;

import org.slf4j.*;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.annotation.*;
import vn.staynest.exception.ResourceConflictException;
import vn.staynest.exception.InvalidRequestException;
import org.springframework.security.access.prepost.PreAuthorize;
import vn.staynest.feature.payment.dto.RefundProgressResponse;

@Service
@Transactional(propagation = Propagation.NOT_SUPPORTED)
public class RefundService {
    public record Result(int httpStatus, RefundProgressResponse response) {
    }

    private static final Logger log = LoggerFactory.getLogger(RefundService.class);
    private final RefundTransactions transactions;
    private final RefundGatewayRegistry gateways;

    public RefundService(RefundTransactions transactions, RefundGatewayRegistry gateways) {
        this.transactions = transactions;
        this.gateways = gateways;
    }

    public Result process(Long paymentId) {
        RefundTransactions.Prepared prepared;
        try {
            prepared = transactions.prepare(paymentId, gateways.methods());
        } catch (DataAccessException | TransactionException | jakarta.persistence.PessimisticLockException
                | jakarta.persistence.LockTimeoutException ex) {
            throw new ResourceConflictException("Chưa thể chuẩn bị hoàn tiền, vui lòng thử lại", ex);
        }
        return dispatch(prepared, paymentId);
    }

    @PreAuthorize("hasRole('ADMIN')")
    public Result retryAsAdmin(Long paymentId) {
        if (paymentId == null || paymentId <= 0) {
            throw new InvalidRequestException("Payment ID phải dương");
        }
        RefundTransactions.Prepared prepared;
        try {
            prepared = transactions.prepareAdminRetry(paymentId, gateways.methods());
        } catch (DataAccessException | TransactionException | jakarta.persistence.PessimisticLockException
                | jakarta.persistence.LockTimeoutException ex) {
            throw new ResourceConflictException("Chưa thể chuẩn bị retry hoàn tiền, vui lòng thử lại", ex);
        }
        return dispatch(prepared, paymentId);
    }

    public Result processDue(Long paymentId) {
        var prepared = transactions.prepareDue(paymentId, gateways.methods());
        return prepared == null ? null : dispatch(prepared, paymentId);
    }

    private Result dispatch(RefundTransactions.Prepared prepared, Long paymentId) {
        if (prepared.request() == null) {
            return new Result(200, prepared.response());
        }
        var request = prepared.request();
        RefundGateway.Result result;
        try {
            result = gateways.find(request.method()).orElseThrow().refund(request);
            result = result == null ? RefundGateway.Result.unknown() : result.verifiedFor(request);
        } catch (Exception ex) {
            log.warn("Refund outcome unknown for payment {}", paymentId);
            result = RefundGateway.Result.unknown();
        }
        try {
            var response = transactions.record(request, result);
            return new Result(response.paymentStatus() == Payment.PaymentStatus.REFUND_PENDING ? 202 : 200, response);
        } catch (DataAccessException | TransactionException | jakarta.persistence.PessimisticLockException
                | jakarta.persistence.LockTimeoutException | ResourceConflictException ex) {
            log.warn("Refund result not persisted for payment {}; reconcile using existing reference", paymentId);
            return new Result(202, prepared.response());
        }
    }
}
