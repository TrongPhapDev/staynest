package vn.staynest.feature.search;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import jakarta.persistence.criteria.*;

import org.springframework.stereotype.Repository;

import vn.staynest.dto.ResultPageDTO;
import vn.staynest.feature.availability.RoomAvailability;
import vn.staynest.feature.cancellationpolicy.CancellationPolicy;
import vn.staynest.feature.partneraccount.Partner;
import vn.staynest.feature.property.Property;
import vn.staynest.feature.rateplan.RatePlan;
import vn.staynest.feature.roomtype.RoomType;
import vn.staynest.feature.search.dto.PropertySearchResponse;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;

@Repository
public class CriteriaPropertySearchRepository {
    private final EntityManager em;

    public CriteriaPropertySearchRepository(EntityManager em) {
        this.em = em;
    }

    public ResultPageDTO<PropertySearchResponse> search(SearchCriteria criteria) {
        var cb = em.getCriteriaBuilder();
        var countQuery = cb.createQuery(Long.class);
        var countScope = scope(countQuery.from(RatePlan.class));
        countQuery
                .select(cb.count(countScope.rate()))
                .where(winner(cb, countQuery, countScope, criteria));
        long count = em.createQuery(countQuery).getSingleResult();
        if (count == 0 || (long) criteria.page() * criteria.size() >= count) {
            return ResultPageDTO.of(java.util.List.of(), criteria.page(), criteria.size(), count);
        }
        var query = cb.createTupleQuery();
        var scope = scope(query.from(RatePlan.class));
        var total = totalPrice(cb, query, scope, criteria);
        var minimum = minimumAvailable(cb, query, scope, criteria);
        var rating = query.subquery(Double.class);
        var review = rating.from(vn.staynest.feature.review.Review.class);
        rating.select(cb.avg(review.<Integer>get("rating")))
                .where(cb.equal(review.get("property").get("id"), scope.property().get("id")));
        var reviewCount = query.subquery(Long.class);
        var countedReview = reviewCount.from(vn.staynest.feature.review.Review.class);
        reviewCount
                .select(cb.count(countedReview))
                .where(
                        cb.equal(
                                countedReview.get("property").get("id"),
                                scope.property().get("id")));
        query.multiselect(
                        scope.property().get("id").alias("id"),
                        scope.property().get("name").alias("name"),
                        scope.property().get("primaryImageUrl").alias("primaryImageUrl"),
                        scope.property().get("primaryImageAi").alias("primaryImageAi"),
                        scope.property().get("starRating").alias("starRating"),
                        rating.alias("reviewRating"),
                        reviewCount.alias("reviewCount"),
                        scope.room().get("id").alias("roomTypeId"),
                        scope.rate().get("id").alias("ratePlanId"),
                        total.alias("totalPrice"),
                        minimum.alias("minimum"))
                .where(winner(cb, query, scope, criteria));
        if (criteria.sort() == SearchCriteria.Sort.REVIEW_RATING_DESC) {
            query.orderBy(
                    cb.desc(cb.coalesce(rating, -1.0)),
                    cb.asc(total),
                    cb.asc(scope.property().get("id")));
        } else {
            query.orderBy(cb.asc(total), cb.asc(scope.property().get("id")));
        }
        var rows =
                em.createQuery(query)
                        .setFirstResult(Math.toIntExact((long) criteria.page() * criteria.size()))
                        .setMaxResults(criteria.size())
                        .getResultList();
        java.util.List<Long> propertyIds = rows.stream().map(r -> r.get("id", Long.class)).toList();
        java.util.Map<Long, String> latestReviews = new java.util.HashMap<>();
        if (!propertyIds.isEmpty()) {
            @SuppressWarnings("unchecked")
            java.util.List<Object[]> reviewRows = em.createNativeQuery(
                "SELECT property_id, comment FROM (" +
                "SELECT property_id, comment, ROW_NUMBER() OVER (PARTITION BY property_id ORDER BY created_at DESC, id DESC) AS rn " +
                "FROM reviews WHERE property_id IN (:ids) AND comment IS NOT NULL AND TRIM(comment) <> ''" +
                ") t WHERE rn = 1")
                .setParameter("ids", propertyIds)
                .getResultList();
            for (Object[] r : reviewRows) {
                Long pid = ((Number) r[0]).longValue();
                String comment = (String) r[1];
                latestReviews.putIfAbsent(pid, comment);
            }
        }
        return ResultPageDTO.of(
                rows.stream().map(row -> response(row, criteria, latestReviews)).toList(),
                criteria.page(),
                criteria.size(),
                count);
    }

    private PropertySearchResponse response(Tuple row, SearchCriteria criteria, java.util.Map<Long, String> latestReviews) {
        Long propertyId = row.get("id", Long.class);
        return new PropertySearchResponse(
                propertyId,
                row.get("name", String.class),
                row.get("primaryImageUrl", String.class),
                row.get("starRating", Byte.class),
                row.get("reviewRating", Double.class) == null
                        ? null
                        : BigDecimal.valueOf(row.get("reviewRating", Double.class))
                                .setScale(2, java.math.RoundingMode.HALF_UP),
                row.get("reviewCount", Long.class),
                row.get("roomTypeId", Long.class),
                row.get("ratePlanId", Long.class),
                criteria.rooms(),
                criteria.nights(),
                row.get("totalPrice", BigDecimal.class).setScale(0),
                "VND",
                row.get("minimum", Integer.class),
                Boolean.TRUE.equals(row.get("primaryImageAi", Boolean.class)),
                latestReviews.get(propertyId));
    }

    private record Scope(
            Root<RatePlan> rate,
            Join<RatePlan, RoomType> room,
            Join<RoomType, Property> property,
            Join<Property, Partner> partner,
            Join<RatePlan, CancellationPolicy> policy) {}

    private Scope scope(Root<RatePlan> rate) {
        Join<RatePlan, RoomType> room = rate.join("roomType");
        Join<RoomType, Property> property = room.join("property");
        return new Scope(
                rate, room, property, property.join("partner"), rate.join("cancellationPolicy"));
    }

    private Predicate eligible(
            CriteriaBuilder cb, CommonAbstractCriteria query, Scope s, SearchCriteria c) {
        var predicates = new ArrayList<Predicate>();
        predicates.add(cb.equal(s.rate().get("status"), RatePlan.RateStatus.ACTIVE));
        predicates.add(cb.equal(s.room().get("status"), RoomType.RoomStatus.ACTIVE));
        predicates.add(cb.equal(s.property().get("status"), Property.PropertyStatus.ACTIVE));
        predicates.add(cb.equal(s.partner().get("status"), Partner.PartnerStatus.ACTIVE));
        predicates.add(cb.equal(s.policy().get("status"), CancellationPolicy.PolicyStatus.ACTIVE));
        predicates.add(cb.or(
                cb.equal(s.property().get("city"), c.city()),
                cb.like(cb.lower(s.property().get("name")), "%" + c.city().toLowerCase() + "%")));
        predicates.add(
                cb.ge(
                        cb.prod(
                                s.room().<Integer>get("maxAdults").as(Long.class),
                                (long) c.rooms()),
                        (long) c.adults()));
        predicates.add(
                cb.ge(
                        cb.prod(
                                s.room().<Integer>get("maxChildren").as(Long.class),
                                (long) c.rooms()),
                        (long) c.children()));
        if (c.propertyType() != null) {
            predicates.add(cb.equal(s.property().get("propertyType"), c.propertyType()));
        }
        if (c.starRating() != null) {
            predicates.add(cb.equal(s.property().get("starRating"), c.starRating().byteValue()));
        }
        var days = query.subquery(Long.class);
        var stock = days.from(RoomAvailability.class);
        days.select(cb.count(stock))
                .where(inStay(cb, stock, s, c), cb.ge(stock.get("roomsAvailable"), c.rooms()));

        predicates.add(cb.equal(days, (long) c.nights()));
        return cb.and(predicates.toArray(Predicate[]::new));
    }

    private Predicate winner(
            CriteriaBuilder cb, CommonAbstractCriteria query, Scope s, SearchCriteria c) {
        var total = totalPrice(cb, query, s, c);
        var better = query.subquery(Long.class);
        var rival = scope(better.from(RatePlan.class));
        var rivalTotal = totalPrice(cb, better, rival, c);
        var lowerId =
                cb.or(
                        cb.lessThan(rival.room().get("id"), s.room().get("id")),
                        cb.and(
                                cb.equal(rival.room().get("id"), s.room().get("id")),
                                cb.lessThan(rival.rate().get("id"), s.rate().get("id"))));
        better.select(cb.literal(1L))
                .where(
                        cb.equal(rival.property().get("id"), s.property().get("id")),
                        eligible(cb, better, rival, c),
                        cb.or(
                                cb.lessThan(rivalTotal, total),
                                cb.and(cb.equal(rivalTotal, total), lowerId)));
        var predicates = new ArrayList<Predicate>();
        predicates.add(eligible(cb, query, s, c));
        predicates.add(cb.not(cb.exists(better)));

        if (c.minTotalPrice() != null) {
            predicates.add(cb.ge(total, c.minTotalPrice()));
        }
        if (c.maxTotalPrice() != null) {
            predicates.add(cb.le(total, c.maxTotalPrice()));
        }
        return cb.and(predicates.toArray(Predicate[]::new));
    }

    private Subquery<BigDecimal> totalPrice(
            CriteriaBuilder cb, CommonAbstractCriteria query, Scope s, SearchCriteria c) {
        var sum = query.subquery(BigDecimal.class);
        var stock = sum.from(RoomAvailability.class);
        Expression<BigDecimal> price =
                cb.coalesce(
                        stock.<BigDecimal>get("priceOverride"),
                        s.room().<BigDecimal>get("basePrice"));
        Expression<BigDecimal> factor =
                cb.prod(
                        cb.sum(
                                s.rate().<BigDecimal>get("priceModifierPercent"),
                                new BigDecimal("100")),
                        new BigDecimal("0.01"));
        var nightly = cb.function("round", BigDecimal.class, cb.prod(price, factor), cb.literal(0));
        sum.select(cb.sum(cb.prod(nightly, BigDecimal.valueOf(c.rooms()))))
                .where(inStay(cb, stock, s, c));
        return sum;
    }

    private Subquery<Integer> minimumAvailable(
            CriteriaBuilder cb, CommonAbstractCriteria query, Scope s, SearchCriteria c) {
        var minimum = query.subquery(Integer.class);
        var stock = minimum.from(RoomAvailability.class);
        minimum.select(cb.min(stock.<Integer>get("roomsAvailable"))).where(inStay(cb, stock, s, c));
        return minimum;
    }

    private Predicate inStay(
            CriteriaBuilder cb, Root<RoomAvailability> stock, Scope s, SearchCriteria c) {
        return cb.and(
                cb.equal(stock.get("roomType").get("id"), s.room().get("id")),
                cb.greaterThanOrEqualTo(stock.<LocalDate>get("stayDate"), c.checkIn()),
                cb.lessThan(stock.<LocalDate>get("stayDate"), c.checkOut()));
    }
}
