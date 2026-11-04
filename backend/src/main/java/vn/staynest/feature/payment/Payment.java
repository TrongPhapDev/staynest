package vn.staynest.feature.payment;

import vn.staynest.feature.payment.gateway.PaymentGateway;
import vn.staynest.feature.payment.gateway.RefundGateway;

import java.math.BigDecimal;
import java.time.Instant;
import jakarta.persistence.*;
import org.hibernate.annotations.Check;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import vn.staynest.feature.booking.Booking;

@Entity
@Table(name = "payments", uniqueConstraints = {
        @UniqueConstraint(name = "uk_payments_request_ref", columnNames = "request_ref"),
        @UniqueConstraint(name = "uk_payments_booking_key", columnNames = { "booking_id", "idempotency_key" }),
        @UniqueConstraint(name = "uk_payments_active_booking", columnNames = "active_booking_id"),
        @UniqueConstraint(name = "uk_payments_method_transaction", columnNames = { "payment_method",
                "transaction_ref" }),
        @UniqueConstraint(name = "uk_payments_refund_ref", columnNames = "refund_ref"),
        @UniqueConstraint(name = "uk_payments_id_booking", columnNames = { "id", "booking_id" }) }, indexes = {
                @Index(name = "idx_payments_booking_id", columnList = "booking_id,id"),
                @Index(name = "idx_payments_refund_due", columnList = "payment_status,refund_next_attempt_at,id") })
@Check(constraints = "refund_dispatch_attempts >= 0 and amount > 0 and currency = 'VND' and refund_amount >= 0 and refund_amount <= amount "
        + "and payment_method in ('MOCK','VNPAY','MOMO','STRIPE') "
        + "and payment_status in ('PENDING','SUCCESS','FAILED','REFUND_PENDING','REFUNDED','REFUND_FAILED') "
        + "and (refund_reason is null or refund_reason in ('GUEST_CANCELLATION','LATE_PAYMENT','DUPLICATE_PAYMENT'))")
public class Payment {
    public enum PaymentMethod {
        MOCK, VNPAY, MOMO, STRIPE
    }

    public enum PaymentStatus {
        PENDING, SUCCESS, FAILED, REFUND_PENDING, REFUNDED, REFUND_FAILED
    }

    public enum RefundReason {
        GUEST_CANCELLATION, LATE_PAYMENT, DUPLICATE_PAYMENT
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "booking_id", nullable = false, updatable = false, foreignKey = @ForeignKey(name = "fk_payments_booking"))
    private Booking booking;

    @Column(name = "booking_id", nullable = false, insertable = false, updatable = false)
    private Long owningBookingId;
    @Column(name = "request_ref", nullable = false, updatable = false, length = 64, columnDefinition = "varchar(64) character set ascii collate ascii_bin")
    private String requestRef;
    @Column(name = "idempotency_key", nullable = false, updatable = false, length = 64, columnDefinition = "varchar(64) character set ascii collate ascii_bin")
    private String idempotencyKey;
    @Column(name = "request_hash", nullable = false, updatable = false, length = 64, columnDefinition = "char(64) character set ascii collate ascii_bin")
    private String requestHash;
    @Column(nullable = false, updatable = false, precision = 15, scale = 0)
    private BigDecimal amount;
    @Column(nullable = false, updatable = false, length = 3, columnDefinition = "char(3) character set ascii collate ascii_bin")
    private String currency;
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "payment_method", nullable = false, updatable = false, length = 20, columnDefinition = "varchar(20) character set ascii collate ascii_bin")
    private PaymentMethod paymentMethod;
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "payment_status", nullable = false, length = 20, columnDefinition = "varchar(20) character set ascii collate ascii_bin")
    private PaymentStatus paymentStatus;
    @Column(name = "active_booking_id", insertable = false, updatable = false, columnDefinition = "bigint generated always as (case when payment_status = 'PENDING' then booking_id else null end) stored")
    private Long activeBookingId;
    @Column(name = "transaction_ref", length = 255, columnDefinition = "varchar(255) character set ascii collate ascii_bin")
    private String transactionRef;
    @Column(name = "payment_url", length = 2000)
    private String paymentUrl;
    @Column(name = "paid_at")
    private Instant paidAt;
    @org.hibernate.annotations.ColumnDefault("0")
    @Column(name = "refund_amount", nullable = false, precision = 15, scale = 0)
    private BigDecimal refundAmount;
    @Column(name = "refund_ref", length = 64, columnDefinition = "varchar(64) character set ascii collate ascii_bin")
    private String refundRef;
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "refund_reason", length = 30, columnDefinition = "varchar(30) character set ascii collate ascii_bin")
    private RefundReason refundReason;
    @Column(name = "refunded_at")
    private Instant refundedAt;
    @org.hibernate.annotations.ColumnDefault("0")
    @Column(name = "refund_dispatch_attempts", nullable = false)
    private int refundDispatchAttempts;
    @Column(name = "refund_next_attempt_at")
    private Instant refundNextAttemptAt;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    @Column(name = "updated_at")
    private Instant updatedAt;

    protected Payment() {
    }

    static Payment pending(Booking booking, PaymentAttemptCommand command, BigDecimal amount, Instant now) {
        var payment = new Payment();
        payment.booking = booking;
        payment.requestRef = java.util.UUID.randomUUID().toString();
        payment.idempotencyKey = command.idempotencyKey();
        payment.requestHash = command.requestHash();
        payment.amount = amount;
        payment.currency = "VND";
        payment.paymentMethod = command.paymentMethod();
        payment.paymentStatus = PaymentStatus.PENDING;
        payment.refundAmount = BigDecimal.ZERO;
        payment.createdAt = now;
        payment.updatedAt = now;
        return payment;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    void recordInitiation(PaymentGateway.Result result) {
        if (paymentStatus != PaymentStatus.PENDING || paymentUrl != null) {
            return;
        }
        result = result.sanitized();
        if (result.outcome() == PaymentGateway.Outcome.READY) {
            paymentUrl = result.paymentUrl();
        } else if (result.outcome() == PaymentGateway.Outcome.REJECTED) {
            paymentStatus = PaymentStatus.FAILED;
        }
    }

    boolean hasReceivedMoney() {
        return switch (paymentStatus) {
            case SUCCESS, REFUND_PENDING, REFUNDED, REFUND_FAILED -> true;
            default -> false;
        };
    }

    boolean recordFailure(String reference) {
        if (hasReceivedMoney()) {
            return false;
        }
        boolean changed = paymentStatus != PaymentStatus.FAILED;
        paymentStatus = PaymentStatus.FAILED;
        if (transactionRef == null && reference != null) {
            transactionRef = reference;
            changed = true;
        }
        return changed;
    }

    void recordMoney(String reference, Instant now, RefundReason reason) {
        if (hasReceivedMoney()) {
            return;
        }
        transactionRef = reference;
        paidAt = now;
        if (reason == null) {
            paymentStatus = PaymentStatus.SUCCESS;
        } else {
            paymentStatus = PaymentStatus.REFUND_PENDING;
            refundAmount = amount;
            refundReason = reason;
            refundRef = java.util.UUID.randomUUID().toString();
        }
    }

    public Long getId() {
        return id;
    }

    public void requestCancellationRefund(BigDecimal refund) {
        if (paymentStatus != PaymentStatus.SUCCESS || paidAt == null || transactionRef == null || refund == null
                || refund.signum() < 0 || refund.compareTo(amount) > 0 || refund.stripTrailingZeros().scale() > 0
                || refundRef != null || refundAmount.signum() != 0) {
            throw new vn.staynest.exception.ResourceConflictException(
                    "Payment chưa đủ điều kiện lập yêu cầu hoàn tiền hủy đơn");
        }
        if (refund.signum() == 0) {
            return;
        }
        paymentStatus = PaymentStatus.REFUND_PENDING;
        refundAmount = refund;
        refundReason = RefundReason.GUEST_CANCELLATION;
        refundRef = java.util.UUID.randomUUID().toString();
    }

    public Booking getBooking() {
        return booking;
    }

    void beginRefundRetry() {
        if (paymentStatus == PaymentStatus.REFUND_FAILED) {
            paymentStatus = PaymentStatus.REFUND_PENDING;
        }
    }

    void recordRefundOutcome(RefundGateway.Outcome outcome, Instant now) {
        if (paymentStatus == PaymentStatus.REFUNDED) {
            return;
        }
        if (outcome == RefundGateway.Outcome.CONFIRMED) {
            paymentStatus = PaymentStatus.REFUNDED;
            refundedAt = now;
            refundNextAttemptAt = null;
        } else if (outcome == RefundGateway.Outcome.REJECTED) {
            paymentStatus = PaymentStatus.REFUND_FAILED;
            refundNextAttemptAt = null;
        }

    }

    void scheduleRefundAttempt(Instant now, RefundBackoff backoff) {
        if (refundDispatchAttempts < Integer.MAX_VALUE) {
            refundDispatchAttempts++;
        }
        refundNextAttemptAt = backoff.next(now, refundDispatchAttempts);
    }

    public int getRefundDispatchAttempts() {
        return refundDispatchAttempts;
    }

    public Instant getRefundNextAttemptAt() {
        return refundNextAttemptAt;
    }

    public String getRequestRef() {
        return requestRef;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public String getRequestHash() {
        return requestHash;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public PaymentMethod getPaymentMethod() {
        return paymentMethod;
    }

    public PaymentStatus getPaymentStatus() {
        return paymentStatus;
    }

    public Long getActiveBookingId() {
        return activeBookingId;
    }

    public String getTransactionRef() {
        return transactionRef;
    }

    public String getPaymentUrl() {
        return paymentUrl;
    }

    public Instant getPaidAt() {
        return paidAt;
    }

    public BigDecimal getRefundAmount() {
        return refundAmount;
    }

    public String getRefundRef() {
        return refundRef;
    }

    public RefundReason getRefundReason() {
        return refundReason;
    }

    public Instant getRefundedAt() {
        return refundedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
