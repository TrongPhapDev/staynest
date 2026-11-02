package vn.staynest.feature.booking;

import java.math.BigDecimal;
import java.time.*;
import jakarta.persistence.*;
import org.hibernate.annotations.Check;
import org.hibernate.annotations.Immutable;
import vn.staynest.feature.cancellationpolicy.CancellationPolicy;
import vn.staynest.feature.rateplan.RatePlan;

@Entity
@Immutable
@Table(name = "booking_policy_snapshots", uniqueConstraints = @UniqueConstraint(name = "uk_booking_policy_booking", columnNames = "booking_id"))
@Check(constraints = "free_cancel_before_hours >= 0 and penalty_percent >= 0 and penalty_percent <= 100")
public class BookingPolicySnapshot {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "booking_id", nullable = false, unique = true, updatable = false, foreignKey = @ForeignKey(name = "fk_booking_policy_booking"))
    private Booking booking;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cancellation_policy_id", nullable = false, updatable = false, foreignKey = @ForeignKey(name = "fk_booking_policy_source"))
    private CancellationPolicy cancellationPolicy;
    @Column(name = "policy_name", nullable = false, updatable = false, length = 150)
    private String policyName;
    @Column(name = "free_cancel_before_hours", nullable = false, updatable = false)
    private int freeCancelBeforeHours;
    @Column(name = "free_cancel_deadline_at", updatable = false)
    private Instant freeCancelDeadlineAt;
    @Column(name = "penalty_percent", nullable = false, updatable = false, precision = 5, scale = 2)
    private BigDecimal penaltyPercent;
    @Column(name = "is_refundable", nullable = false, updatable = false)
    private boolean refundable;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected BookingPolicySnapshot() {
    }

    static BookingPolicySnapshot snapshot(Booking booking, RatePlan rate, Instant now) {
        var policy = rate.getCancellationPolicy();
        var row = new BookingPolicySnapshot();
        row.booking = booking;
        row.cancellationPolicy = policy;
        row.policyName = policy.getName();
        row.freeCancelBeforeHours = policy.getFreeCancelBeforeHours();
        row.freeCancelDeadlineAt = row.freeCancelBeforeHours == 0 ? null
                : booking.getCheckInAt().minus(Duration.ofHours(row.freeCancelBeforeHours));
        row.penaltyPercent = policy.getPenaltyPercent();
        row.refundable = rate.isRefundable();
        row.createdAt = now;
        return row;
    }

    public Long getId() {
        return id;
    }

    public Booking getBooking() {
        return booking;
    }

    public CancellationPolicy getCancellationPolicy() {
        return cancellationPolicy;
    }

    public String getPolicyName() {
        return policyName;
    }

    public int getFreeCancelBeforeHours() {
        return freeCancelBeforeHours;
    }

    public Instant getFreeCancelDeadlineAt() {
        return freeCancelDeadlineAt;
    }

    public BigDecimal getPenaltyPercent() {
        return penaltyPercent;
    }

    public boolean isRefundable() {
        return refundable;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
