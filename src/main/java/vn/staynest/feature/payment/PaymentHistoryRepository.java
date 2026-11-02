package vn.staynest.feature.payment;

import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;
import vn.staynest.dto.ResultPageDTO;
import vn.staynest.feature.payment.dto.PaymentHistoryResponse;

@Repository
public class PaymentHistoryRepository {
    private final EntityManager em;

    public PaymentHistoryRepository(EntityManager em) {
        this.em = em;
    }

    public ResultPageDTO<PaymentHistoryResponse.Attempt> page(PaymentHistoryQuery input) {
        var cb = em.getCriteriaBuilder();
        var countQuery = cb.createQuery(Long.class);
        var counted = countQuery.from(Payment.class);
        countQuery.select(cb.count(counted)).where(cb.equal(counted.get("booking").get("id"), input.bookingId()));
        long total = em.createQuery(countQuery).getSingleResult();
        var query = cb.createQuery(PaymentHistoryResponse.Attempt.class);
        var p = query.from(Payment.class);
        query.select(cb.construct(PaymentHistoryResponse.Attempt.class, p.get("id"), p.get("paymentMethod"),
                p.get("paymentStatus"),
                p.get("amount"), p.get("currency"), p.get("paidAt"), p.get("refundAmount"), p.get("refundReason"),
                p.get("refundedAt"), p.get("createdAt"), p.get("updatedAt")))
                .where(cb.equal(p.get("booking").get("id"), input.bookingId())).orderBy(cb.desc(p.get("id")));
        var rows = em.createQuery(query).setFirstResult((int) ((long) input.page() * input.size()))
                .setMaxResults(input.size()).getResultList();
        return ResultPageDTO.of(rows, input.page(), input.size(), total);
    }
}
