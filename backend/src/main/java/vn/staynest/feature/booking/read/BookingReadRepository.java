package vn.staynest.feature.booking.read;

import vn.staynest.feature.booking.*;

import java.time.Instant;
import java.util.*;
import jakarta.persistence.*;
import jakarta.persistence.criteria.*;
import org.springframework.stereotype.Repository;
import vn.staynest.dto.ResultPageDTO;
import vn.staynest.feature.booking.dto.BookingSummaryResponse;
import vn.staynest.feature.user.User;
import vn.staynest.feature.partneraccount.Partner;

@Repository
public class BookingReadRepository {
    public record PageRead(ResultPageDTO<BookingSummaryResponse> page, List<Long> overdueIds) {
    }

    private final EntityManager em;

    public BookingReadRepository(EntityManager em) {
        this.em = em;
    }

    public PageRead page(User actor, BookingListQuery query, Instant asOf, java.time.Clock clock) {
        var cb = em.getCriteriaBuilder();
        var countQuery = cb.createQuery(Long.class);
        var countRoot = countQuery.from(Booking.class);
        countQuery.select(cb.count(countRoot)).where(listScope(cb, countRoot, actor, query, asOf));
        long total = em.createQuery(countQuery).getSingleResult();
        if (total == 0 || (long) query.page() * query.size() >= total) {
            return new PageRead(ResultPageDTO.of(List.of(), query.page(), query.size(), total), List.of());
        }
        var select = cb.createTupleQuery();
        var root = select.from(Booking.class);
        select.multiselect(root.get("id").alias("id"), root.get("property").get("id").alias("propertyId"),
                root.get("checkInDate").alias("checkInDate"), root.get("checkOutDate").alias("checkOutDate"),
                root.get("adults").alias("adults"), root.get("children").alias("children"),
                root.get("totalPrice").alias("totalPrice"),
                root.get("currency").alias("currency"), root.get("status").alias("status"),
                root.get("expiresAt").alias("expiresAt"), root.get("createdAt").alias("createdAt"))
                .where(listScope(cb, root, actor, query, asOf))
                .orderBy(cb.desc(root.get("createdAt")), cb.desc(root.get("id")));
        var rows = em.createQuery(select).setFirstResult(Math.toIntExact((long) query.page() * query.size()))
                .setMaxResults(query.size()).getResultList();
        var due = new ArrayList<Long>();
        var summaries = new ArrayList<BookingSummaryResponse>();
        var now = clock.instant();
        for (var row : rows) {
            var status = row.get("status", Booking.BookingStatus.class);
            var expiry = row.get("expiresAt", Instant.class);
            var id = row.get("id", Long.class);
            if (status == Booking.BookingStatus.PENDING && !now.isBefore(expiry)) {
                due.add(id);
            }
            summaries.add(new BookingSummaryResponse(id, row.get("propertyId", Long.class),
                    row.get("checkInDate", java.time.LocalDate.class),
                    row.get("checkOutDate", java.time.LocalDate.class), row.get("adults", Integer.class),
                    row.get("children", Integer.class),
                    row.get("totalPrice", java.math.BigDecimal.class), row.get("currency", String.class), status.name(),
                    expiry, row.get("createdAt", Instant.class)));
        }
        return new PageRead(ResultPageDTO.of(summaries, query.page(), query.size(), total), List.copyOf(due));
    }

    private Predicate listScope(CriteriaBuilder cb, Root<Booking> root, User actor, BookingListQuery query,
            Instant asOf) {
        var clauses = new ArrayList<Predicate>();
        if (query.view() == BookingListQuery.View.MY) {
            clauses.add(cb.equal(root.get("user").get("id"), actor.getId()));
        }
        if (query.propertyId() != null) {
            clauses.add(cb.equal(root.get("property").get("id"), query.propertyId()));
        }
        if (query.view() == BookingListQuery.View.PROPERTY && actor.getRole() != User.UserRole.ADMIN) {
            clauses.add(cb.equal(root.get("property").get("partner").get("userId"), actor.getId()));
            clauses.add(cb.equal(root.get("property").get("partner").get("status"), Partner.PartnerStatus.ACTIVE));
        }
        if (query.arrival() != null) {
            clauses.add(cb.equal(root.get("checkInDate"), query.arrival()));
        }
        if (query.departure() != null) {
            clauses.add(cb.equal(root.get("checkOutDate"), query.departure()));
        }
        if (query.keyword() != null && !query.keyword().isBlank()) {
            String keyword = query.keyword().trim().toLowerCase(java.util.Locale.ROOT);
            String pattern = "%" + keyword.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
            var name = cb.like(cb.lower(root.get("contactName")), pattern, '!');
            if (keyword.matches("[0-9]{1,18}")) {
                clauses.add(cb.or(name, cb.equal(root.get("id"), Long.parseLong(keyword))));
            } else {
                clauses.add(name);
            }
        }
        var due = cb.and(cb.equal(root.get("status"), Booking.BookingStatus.PENDING),
                cb.lessThanOrEqualTo(root.<Instant>get("expiresAt"), asOf));
        if (query.status() == Booking.BookingStatus.EXPIRED) {
            clauses.add(cb.or(cb.equal(root.get("status"), Booking.BookingStatus.EXPIRED), due));
        } else if (query.status() == Booking.BookingStatus.PENDING) {
            clauses.add(cb.and(cb.equal(root.get("status"), Booking.BookingStatus.PENDING),
                    cb.greaterThan(root.<Instant>get("expiresAt"), asOf)));
        } else if (query.status() != null) {
            clauses.add(cb.equal(root.get("status"), query.status()));
        }
        return cb.and(clauses.toArray(Predicate[]::new));
    }

    public Optional<Booking> visible(User actor, Long id) {
        var cb = em.getCriteriaBuilder();
        var query = cb.createQuery(Booking.class);
        var root = query.from(Booking.class);
        Predicate scope = cb.equal(root.get("user").get("id"), actor.getId());
        if (actor.getRole() == User.UserRole.ADMIN) {
            scope = cb.conjunction();
        } else if (actor.getRole() == User.UserRole.PARTNER) {
            scope = cb.or(scope, cb.and(cb.equal(root.get("property").get("partner").get("userId"), actor.getId()),
                    cb.equal(root.get("property").get("partner").get("status"), Partner.PartnerStatus.ACTIVE)));
        }
        query.select(root).where(cb.equal(root.get("id"), id), scope);
        return em.createQuery(query).setMaxResults(1).getResultList().stream().findFirst();
    }
}
