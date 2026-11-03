package vn.staynest.feature.payment;

import vn.staynest.feature.payment.gateway.PaymentGateway;
import vn.staynest.feature.payment.gateway.PaymentGatewayRegistry;

import org.slf4j.*;
import org.springframework.dao.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.annotation.*;
import vn.staynest.exception.*;
import vn.staynest.feature.payment.dto.*;

@Service
@PreAuthorize("hasAnyRole('GUEST','PARTNER','ADMIN')")
@Transactional(propagation = Propagation.NOT_SUPPORTED)
public class PaymentInitiationService {
    public record Result(int httpStatus, PaymentInitiationResponse response) {
    }

    private static final Logger log = LoggerFactory.getLogger(PaymentInitiationService.class);
    private final PaymentInitiationTransactions transactions;
    private final PaymentGatewayRegistry gateways;

    public PaymentInitiationService(PaymentInitiationTransactions transactions, PaymentGatewayRegistry gateways) {
        this.transactions = transactions;
        this.gateways = gateways;
    }

    public Result resume(Long bookingId) {
        if (bookingId == null || bookingId <= 0) throw new InvalidRequestException("Booking ID không hợp lệ");
        var prepared = transactions.resume(bookingId);
        check(prepared);
        return new Result(prepared.response().paymentUrl() == null ? 202 : 200, prepared.response());
    }

    public Result initiate(InitiatePaymentRequest input, String key) {
        var command = PaymentAttemptCommand.from(input, key);
        var gateway = gateways.find(command.paymentMethod());
        PaymentInitiationTransactions.Prepared prepared;
        try {
            try {
                prepared = transactions.prepare(command, gateway.isPresent());
            } catch (DataIntegrityViolationException duplicate) {
                prepared = transactions.prepare(command, gateway.isPresent());
            }
        } catch (DataAccessException | TransactionException | jakarta.persistence.PessimisticLockException
                | jakarta.persistence.LockTimeoutException ex) {
            throw new ResourceConflictException("Chưa thể khởi tạo thanh toán, vui lòng thử lại", ex);
        }
        check(prepared);
        if (!prepared.callGateway()) {
            return new Result(200, prepared.response());
        }
        var request = prepared.response().gatewayRequest();
        PaymentGateway.Result result;
        try {
            result = gateway.orElseThrow(PaymentUnavailableException::new).initiate(request);
            result = result == null ? PaymentGateway.Result.unknown() : result.sanitized();
        } catch (Exception ex) {
            log.warn("Payment initiation outcome unknown for payment {}", request.paymentId());
            result = PaymentGateway.Result.unknown();
        }
        PaymentInitiationTransactions.Prepared recorded;
        try {
            recorded = transactions.record(request, result);
        } catch (DataAccessException | TransactionException | jakarta.persistence.PessimisticLockException
                | jakarta.persistence.LockTimeoutException ex) {
            log.warn("Payment initiation result not persisted for payment {}", request.paymentId());
            return new Result(202, prepared.response().uncertain());
        }
        check(recorded);
        var response = recorded.response();
        boolean unknown = response.paymentStatus() == Payment.PaymentStatus.PENDING && response.paymentUrl() == null;
        return new Result(unknown ? 202 : prepared.created() ? 201 : 200, response);
    }

    private void check(PaymentInitiationTransactions.Prepared prepared) {
        if (prepared.rejection() == null) {
            return;
        }
        switch (prepared.rejection()) {
            case ACTIVE -> throw new ActivePaymentConflictException(prepared.activeId());
            case HASH -> throw new ResourceConflictException("Idempotency-Key đã được dùng với nội dung khác");
            case STATE ->
                throw new ResourceConflictException("Booking không còn PENDING hoặc đã hết hạn để thanh toán");
            case UNAVAILABLE -> throw new PaymentUnavailableException();
        }
    }
}
