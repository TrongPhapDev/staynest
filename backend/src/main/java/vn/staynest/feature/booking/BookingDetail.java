package vn.staynest.feature.booking;

import java.math.BigDecimal;
import java.time.LocalDate;
import jakarta.persistence.*;
import org.hibernate.annotations.Check;
import org.hibernate.annotations.Immutable;
import vn.staynest.feature.roomtype.RoomType;
import vn.staynest.feature.rateplan.RatePlan;
import vn.staynest.feature.booking.dto.BookingNightPrice;

@Entity
@Immutable
@Table(name = "booking_details", uniqueConstraints = @UniqueConstraint(name = "uk_booking_details_booking_date", columnNames = {
        "booking_id", "stay_date" }))
@Check(constraints = "quantity >= 1 and quantity <= 10 and price_per_night >= 0")
public class BookingDetail {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "booking_id", nullable = false, updatable = false, foreignKey = @ForeignKey(name = "fk_booking_details_booking"))
    private Booking booking;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_type_id", nullable = false, updatable = false, foreignKey = @ForeignKey(name = "fk_booking_details_room_type"))
    private RoomType roomType;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rate_plan_id", nullable = false, updatable = false, foreignKey = @ForeignKey(name = "fk_booking_details_rate_plan"))
    private RatePlan ratePlan;
    @Column(name = "stay_date", nullable = false, updatable = false)
    private LocalDate stayDate;
    @Column(nullable = false, updatable = false)
    private int quantity;
    @Column(name = "price_per_night", nullable = false, updatable = false, precision = 15, scale = 0)
    private BigDecimal pricePerNight;

    protected BookingDetail() {
    }

    static BookingDetail snapshot(Booking booking, RoomType room, RatePlan rate, int quantity,
            BookingNightPrice night) {
        var row = new BookingDetail();
        row.booking = booking;
        row.roomType = room;
        row.ratePlan = rate;
        row.quantity = quantity;
        row.stayDate = night.stayDate();
        row.pricePerNight = night.pricePerNight();
        return row;
    }

    public Long getId() {
        return id;
    }

    public Booking getBooking() {
        return booking;
    }

    public RoomType getRoomType() {
        return roomType;
    }

    public RatePlan getRatePlan() {
        return ratePlan;
    }

    public LocalDate getStayDate() {
        return stayDate;
    }

    public int getQuantity() {
        return quantity;
    }

    public BigDecimal getPricePerNight() {
        return pricePerNight;
    }
}
