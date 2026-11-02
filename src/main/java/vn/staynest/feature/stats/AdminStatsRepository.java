package vn.staynest.feature.stats;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.*;
import org.springframework.stereotype.Repository;
import vn.staynest.feature.booking.Booking;
import vn.staynest.feature.payment.Payment;

   
                                                                              
                  
   
@Repository
public class AdminStatsRepository {
    private final EntityManager em;

    public AdminStatsRepository(EntityManager em) {
        this.em = em;
    }

    public AdminStatsResponse aggregate(AdminStatsQuery input, Instant asOf) {
        var cb = em.getCriteriaBuilder();
        var grouped = cb.createTupleQuery();
        var b = grouped.from(Booking.class);
        grouped.multiselect(b.get("status").alias("status"), cb.count(b).alias("count"))
                .where(range(cb, b.get("createdAt"), input)).groupBy(b.get("status"));
        var counts = new EnumMap<Booking.BookingStatus, Long>(Booking.BookingStatus.class);
        for (var state : Booking.BookingStatus.values()) {
            counts.put(state, 0L);
        }
        for (var row : em.createQuery(grouped).getResultList()) {
            counts.put(row.get("status", Booking.BookingStatus.class), row.get("count", Long.class));
        }
                                                                                  
                                         
        var dueQuery = cb.createQuery(Long.class);
        var due = dueQuery.from(Booking.class);
        dueQuery.select(cb.count(due)).where(range(cb, due.get("createdAt"), input),
                cb.equal(due.get("status"), Booking.BookingStatus.PENDING),
                cb.lessThanOrEqualTo(due.<Instant>get("expiresAt"), asOf));
        long expiredPending = em.createQuery(dueQuery).getSingleResult();
        counts.compute(Booking.BookingStatus.PENDING, (k, v) -> v - expiredPending);
        counts.compute(Booking.BookingStatus.EXPIRED, (k, v) -> v + expiredPending);
        var paid = sum(input, false);
        var refunded = sum(input, true);
        return new AdminStatsResponse(input.from(), input.to(), asOf, "VND", counts, paid, refunded,
                paid.subtract(refunded));
    }

    private BigDecimal sum(AdminStatsQuery input, boolean refunds) {
        var cb = em.getCriteriaBuilder();
        var q = cb.createQuery(BigDecimal.class);
        var p = q.from(Payment.class);
        var state = refunds ? cb.equal(p.get("paymentStatus"), Payment.PaymentStatus.REFUNDED)
                : p.get("paymentStatus").in(
                        Payment.PaymentStatus.SUCCESS, Payment.PaymentStatus.REFUND_PENDING,
                        Payment.PaymentStatus.REFUNDED, Payment.PaymentStatus.REFUND_FAILED);
        q.select(cb.coalesce(cb.sum(p.<BigDecimal>get(refunds ? "refundAmount" : "amount")), BigDecimal.ZERO))
                .where(range(cb, p.get(refunds ? "refundedAt" : "paidAt"), input), cb.equal(p.get("currency"), "VND"),
                        state);
        return em.createQuery(q).getSingleResult();
    }

    private Predicate range(CriteriaBuilder cb, Expression<Instant> time, AdminStatsQuery input) {
        return cb.and(cb.greaterThanOrEqualTo(time, input.from()), cb.lessThan(time, input.to()));
    }
}
