package vn.staynest.feature.payment;

import java.time.Instant;
import java.util.*;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;

@Repository
public class RefundDispatchRepository {
    private final EntityManager em;

    public RefundDispatchRepository(EntityManager em) {
        this.em = em;
    }

    public List<Long> candidates(Instant now, Set<Payment.PaymentMethod> methods, int limit) {
        if (methods.isEmpty()) {
            return List.of();
        }
        var cb = em.getCriteriaBuilder();
        var query = cb.createQuery(Long.class);
        var p = query.from(Payment.class);
        var next = p.<Instant>get("refundNextAttemptAt");
        query.select(p.get("id")).where(cb.equal(p.get("paymentStatus"), Payment.PaymentStatus.REFUND_PENDING),
                p.get("paymentMethod").in(methods), cb.or(cb.isNull(next), cb.lessThanOrEqualTo(next, now)))
                .orderBy(cb.asc(cb.coalesce(next, p.<Instant>get("createdAt"))), cb.asc(p.get("id")));
        return em.createQuery(query).setMaxResults(limit).getResultList();
    }
}
