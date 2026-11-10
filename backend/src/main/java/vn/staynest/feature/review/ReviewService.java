package vn.staynest.feature.review;

import jakarta.persistence.EntityManager;
import jakarta.validation.constraints.*;

import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import vn.staynest.dto.ResultPageDTO;
import vn.staynest.exception.*;
import vn.staynest.feature.booking.*;
import vn.staynest.feature.partneraccount.*;
import vn.staynest.feature.property.*;
import vn.staynest.feature.user.User;

import java.time.*;
import java.util.*;

@Service
@Transactional(readOnly = true)
public class ReviewService {
    public record Create(
            @NotNull @Positive Long bookingId,
            @Min(1) @Max(5) int rating,
            @NotBlank @Size(max = 2000) String comment) {}

    public record Reply(
            @NotBlank @Size(max = 2000) String response, @NotNull @PositiveOrZero Long version) {}

    public record Item(
            Long id,
            Long bookingId,
            String author,
            int rating,
            String comment,
            Instant createdAt,
            LocalDate checkIn,
            LocalDate checkOut,
            String ownerResponse,
            Instant responseAt,
            long version) {}

    public record Summary(
            long count,
            Double average,
            Map<Integer, Long> distribution,
            ResultPageDTO<Item> reviews) {}

    public record Eligible(Long id, LocalDate checkIn, LocalDate checkOut) {}

    private final ReviewRepository reviews;
    private final BookingRepository bookings;
    private final BookingReadAccess access;
    private final PropertyRepository properties;
    private final PartnerRepository partners;
    private final EntityManager em;
    private final Clock clock;

    public ReviewService(
            ReviewRepository reviews,
            BookingRepository bookings,
            BookingReadAccess access,
            PropertyRepository properties,
            PartnerRepository partners,
            EntityManager em,
            Clock clock) {
        this.reviews = reviews;
        this.bookings = bookings;
        this.access = access;
        this.properties = properties;
        this.partners = partners;
        this.em = em;
        this.clock = clock;
    }

    @Transactional
    public Item create(Create input) {
        var actor = access.actor(true);
        var booking = bookings.findLockedById(input.bookingId()).orElseThrow(this::missing);
        em.refresh(booking);
        if (!booking.getUser().getId().equals(actor.getId())) throw missing();
        if (reviews.existsByBooking_Id(booking.getId()))
            throw new ResourceConflictException("Bạn đã đánh giá lượt lưu trú này");
        return item(
                reviews.saveAndFlush(
                        new Review(booking, input.rating(), input.comment(), clock.instant())));
    }

    @Transactional
    public Item reply(Long id, Reply input) {
        var actor = access.actor(true);
        var snapshot = reviews.findById(id).orElseThrow(this::missing);
        var property = snapshot.getProperty();
        requireOwner(actor, property);
        var partner =
                partners.findLockedById(property.getPartner().getId()).orElseThrow(this::missing);
        em.refresh(partner);
        property = properties.findLockedById(property.getId()).orElseThrow(this::missing);
        em.refresh(property);
        requireOwner(actor, property);
        var review = reviews.findLockedById(id).orElseThrow(this::missing);
        em.refresh(review);
        review.reply(input.response(), input.version(), clock.instant());
        reviews.flush();
        return item(review);
    }

    public Summary list(Long propertyId, int page, int size, Integer rating, String order) {
        var property = properties.findByIdAndStatusAndPartner_Status(propertyId,
                Property.PropertyStatus.ACTIVE, Partner.PartnerStatus.ACTIVE).orElseThrow(this::missing);
        return summarize(property.getId(), page, size, rating, order);
    }

    public Summary listManaged(Long propertyId, int page, int size, Integer rating, String order) {
        var actor = access.actor(false);
        var property = properties.findById(propertyId).orElseThrow(this::missing);
        requireOwner(actor, property);
        return summarize(property.getId(), page, size, rating, order);
    }

    private Summary summarize(Long propertyId, int page, int size, Integer rating, String order) {
        if (page < 0
                || page > 100000
                || size < 1
                || size > 20
                || rating != null && (rating < 1 || rating > 5))
            throw new InvalidRequestException("Bộ lọc đánh giá không hợp lệ");
        Sort sort =
                switch (order) {
                    case "NEWEST" -> Sort.by(Sort.Direction.DESC, "createdAt", "id");
                    case "HIGHEST" -> Sort.by(Sort.Order.desc("rating"), Sort.Order.desc("id"));
                    case "LOWEST" -> Sort.by(Sort.Order.asc("rating"), Sort.Order.desc("id"));
                    default -> throw new InvalidRequestException("Thứ tự đánh giá không hợp lệ");
                };
        var result =
                reviews.findAll(
                        (root, q, cb) ->
                                rating == null
                                        ? cb.equal(root.get("property").get("id"), propertyId)
                                        : cb.and(
                                                cb.equal(
                                                        root.get("property").get("id"),
                                                        propertyId),
                                                cb.equal(root.get("rating"), rating)),
                        PageRequest.of(page, size, sort));
        var cb = em.getCriteriaBuilder();
        var q = cb.createTupleQuery();
        var root = q.from(Review.class);
        q.multiselect(root.get("rating"), cb.count(root))
                .where(cb.equal(root.get("property").get("id"), propertyId))
                .groupBy(root.get("rating"));
        var distribution = new TreeMap<Integer, Long>();
        for (int i = 1; i <= 5; i++) distribution.put(i, 0L);
        for (var row : em.createQuery(q).getResultList())
            distribution.put((Integer) row.get(0), (Long) row.get(1));
        long count = distribution.values().stream().mapToLong(Long::longValue).sum();
        double total =
                distribution.entrySet().stream().mapToDouble(e -> e.getKey() * e.getValue()).sum();
        return new Summary(
                count,
                count == 0 ? null : Math.round(total / count * 10) / 10.0,
                distribution,
                ResultPageDTO.of(
                        result.getContent().stream().map(this::item).toList(),
                        page,
                        size,
                        result.getTotalElements()));
    }

    public List<Eligible> eligible(Long propertyId) {
        var actor = access.actor(false);
        var cb = em.getCriteriaBuilder();
        var q = cb.createQuery(Booking.class);
        var b = q.from(Booking.class);
        var sub = q.subquery(Long.class);
        var r = sub.from(Review.class);
        sub.select(r.get("id")).where(cb.equal(r.get("booking"), b));
        q.select(b)
                .where(
                        cb.equal(b.get("user").get("id"), actor.getId()),
                        cb.equal(b.get("property").get("id"), propertyId),
                        cb.equal(b.get("status"), Booking.BookingStatus.COMPLETED),
                        cb.not(cb.exists(sub)))
                .orderBy(cb.desc(b.get("id")));
        return em.createQuery(q).setMaxResults(50).getResultList().stream()
                .map(x -> new Eligible(x.getId(), x.getCheckInDate(), x.getCheckOutDate()))
                .toList();
    }

    private Item item(Review r) {
        var b = r.getBooking();
        return new Item(
                r.getId(),
                b.getId(),
                b.getUser().getFullName(),
                r.getRating(),
                r.getComment(),
                r.getCreatedAt(),
                b.getCheckInDate(),
                b.getCheckOutDate(),
                r.getOwnerResponse(),
                r.getResponseAt(),
                r.getVersion());
    }

    private void requireOwner(User actor, Property p) {
        if (actor.getRole() == User.UserRole.ADMIN) return;
        if (actor.getRole() != User.UserRole.PARTNER
                || !actor.getId().equals(p.getPartner().getUserId())
                || p.getPartner().getStatus() != Partner.PartnerStatus.ACTIVE) throw missing();
    }

    private ResourceNotFoundException missing() {
        return new ResourceNotFoundException("Không tìm thấy đánh giá hoặc lượt lưu trú");
    }
}

