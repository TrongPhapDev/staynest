package vn.staynest.feature.review;

import jakarta.persistence.*;

import org.hibernate.annotations.Check;

import vn.staynest.feature.booking.Booking;

import java.time.Instant;

@Entity
@Table(
        name = "reviews",
        uniqueConstraints =
                @UniqueConstraint(name = "uk_reviews_booking", columnNames = "booking_id"),
        indexes =
                @Index(
                        name = "idx_reviews_property_created",
                        columnList = "property_id,created_at"))
@Check(constraints = "rating >= 1 and rating <= 5")
public class Review {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "booking_id",
            nullable = false,
            updatable = false,
            foreignKey = @ForeignKey(name = "fk_reviews_booking"))
    private Booking booking;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "property_id",
            nullable = false,
            updatable = false,
            foreignKey = @ForeignKey(name = "fk_reviews_property"))
    private vn.staynest.feature.property.Property property;

    @Column(nullable = false)
    private int rating;

    @Column(nullable = false, length = 2000)
    private String comment;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(length = 2000)
    private String ownerResponse;

    private Instant responseAt;
    @Version private long version;

    protected Review() {}

    public Review(Booking booking, int rating, String comment, Instant now) {
        if (booking.getStatus() != Booking.BookingStatus.COMPLETED)
            throw new vn.staynest.exception.InvalidRequestException(
                    "Chỉ đánh giá sau khi hoàn tất lưu trú");
        if (rating < 1 || rating > 5)
            throw new vn.staynest.exception.InvalidRequestException("Điểm đánh giá từ 1 đến 5");
        this.booking = booking;
        this.property = booking.getProperty();
        this.rating = rating;
        this.comment = comment.trim();
        this.createdAt = now;
    }

    public void reply(String text, long expected, Instant now) {
        if (expected != version)
            throw new vn.staynest.exception.ResourceConflictException(
                    "Phản hồi đã thay đổi, vui lòng tải lại");
        ownerResponse = text.trim();
        responseAt = now;
    }

    public Long getId() {
        return id;
    }

    public Booking getBooking() {
        return booking;
    }

    public vn.staynest.feature.property.Property getProperty() {
        return property;
    }

    public int getRating() {
        return rating;
    }

    public String getComment() {
        return comment;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public String getOwnerResponse() {
        return ownerResponse;
    }

    public Instant getResponseAt() {
        return responseAt;
    }

    public long getVersion() {
        return version;
    }
}
