package vn.staynest.feature.booking;

import java.math.BigDecimal;
import java.time.*;
import jakarta.persistence.*;
import org.hibernate.annotations.Check;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import vn.staynest.feature.user.User;
import vn.staynest.feature.property.Property;
import vn.staynest.feature.payment.Payment;
import vn.staynest.feature.promotion.Promotion;
import vn.staynest.feature.booking.dto.BookingCommand;
import vn.staynest.feature.booking.dto.BookingNightPrice;

@Entity
@Table(name = "bookings", uniqueConstraints = @UniqueConstraint(name = "uk_bookings_user_key", columnNames = {
        "user_id", "idempotency_key" }), indexes = {
                @Index(name = "idx_bookings_user_created", columnList = "user_id,created_at"),
                @Index(name = "idx_bookings_property_status_date", columnList = "property_id,status,check_in_date"),
                @Index(name = "idx_bookings_status_expires", columnList = "status,expires_at") })
@Check(constraints = "check_out_date > check_in_date and check_out_at > check_in_at and adults >= 1 and children >= 0 "
        + "and original_price >= 0 and discount_amount >= 0 and discount_amount <= original_price "
        + "and total_price = original_price - discount_amount and currency = 'VND' "
        + "and status in ('PENDING','CONFIRMED','CANCELLED','CHECKED_IN','COMPLETED','NO_SHOW','EXPIRED') "
        + "and (status <> 'PENDING' or expires_at is not null)")
public class Booking {
    public enum BookingStatus {
        PENDING, CONFIRMED, CANCELLED, CHECKED_IN, COMPLETED, NO_SHOW, EXPIRED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, updatable = false, foreignKey = @ForeignKey(name = "fk_bookings_user"))
    private User user;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "property_id", nullable = false, updatable = false, foreignKey = @ForeignKey(name = "fk_bookings_property"))
    private Property property;
    @Column(name = "check_in_date", nullable = false, updatable = false)
    private LocalDate checkInDate;
    @Column(name = "check_out_date", nullable = false, updatable = false)
    private LocalDate checkOutDate;
    @Column(name = "check_in_at", nullable = false, updatable = false)
    private Instant checkInAt;
    @Column(name = "check_out_at", nullable = false, updatable = false)
    private Instant checkOutAt;
    @Column(nullable = false, updatable = false)
    private int adults;
    @Column(nullable = false, updatable = false)
    private int children;
    @Column(name = "contact_name", nullable = false, updatable = false, length = 150)
    private String contactName;
    @Column(name = "contact_email", nullable = false, updatable = false, length = 255)
    private String contactEmail;
    @Column(name = "contact_phone", nullable = false, updatable = false, length = 30)
    private String contactPhone;
    @Column(name = "original_price", nullable = false, updatable = false, precision = 15, scale = 0)
    private BigDecimal originalPrice;
    @org.hibernate.annotations.ColumnDefault("0")
    @Column(name = "discount_amount", nullable = false, updatable = false, precision = 15, scale = 0)
    private BigDecimal discountAmount;
    @Column(name = "total_price", nullable = false, updatable = false, precision = 15, scale = 0)
    private BigDecimal totalPrice;
    @Column(nullable = false, updatable = false, length = 3, columnDefinition = "char(3)")
    private String currency;
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private BookingStatus status;
    @Column(name = "expires_at")
    private Instant expiresAt;
    @Column(name = "confirmed_payment_id")
    private Long confirmedPaymentId;
                                                                                  
                                 
    @OneToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumns(value = {
            @JoinColumn(name = "confirmed_payment_id", referencedColumnName = "id", insertable = false, updatable = false),
            @JoinColumn(name = "id", referencedColumnName = "booking_id", insertable = false, updatable = false) }, foreignKey = @ForeignKey(name = "fk_bookings_confirmed_payment"))
    private Payment confirmedPayment;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "promotion_id", nullable = true, updatable = false, foreignKey = @ForeignKey(name = "fk_bookings_promotion"))
    private Promotion promotion;
    @Column(name = "promotion_code", updatable = false, length = 50)
    private String promotionCode;
    @Column(name = "cancelled_at")
    private Instant cancelledAt;
    @Column(name = "cancel_reason", length = 255)
    private String cancelReason;
    @Column(name = "idempotency_key", nullable = false, updatable = false, length = 64, columnDefinition = "varchar(64) character set ascii collate ascii_bin")
    private String idempotencyKey;
    @Column(name = "request_hash", nullable = false, updatable = false, length = 64, columnDefinition = "char(64) character set ascii collate ascii_bin")
    private String requestHash;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    @Column(name = "updated_at")
    private Instant updatedAt;

    protected Booking() {
    }

    static Booking initial(User actor, Property property, BookingCommand command, BigDecimal original, Instant now) {
        var request = command.request();
        var booking = new Booking();
        booking.user = actor;
        booking.property = property;
        booking.checkInDate = request.checkInDate();
        booking.checkOutDate = request.checkOutDate();
        booking.checkInAt = command.checkInAt();
        booking.checkOutAt = command.checkOutAt();
        booking.adults = request.adults();
        booking.children = request.children();
        booking.contactName = request.contactName();
        booking.contactEmail = request.contactEmail();
        booking.contactPhone = request.contactPhone();
        booking.originalPrice = BookingNightPrice.money(original);
        booking.discountAmount = BigDecimal.ZERO;
        booking.totalPrice = booking.originalPrice;
        booking.currency = "VND";
        booking.status = original.signum() == 0 ? BookingStatus.CONFIRMED : BookingStatus.PENDING;
        booking.expiresAt = original.signum() == 0 ? null : now.plus(Duration.ofMinutes(15));
        booking.idempotencyKey = command.idempotencyKey();
        booking.requestHash = command.requestHash();
        booking.createdAt = now;
        booking.updatedAt = now;
        return booking;
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
        updatedAt = createdAt;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    boolean expireIfDue(Instant now) {
        if (status != BookingStatus.PENDING || expiresAt == null || now.isBefore(expiresAt)) {
            return false;
        }
        status = BookingStatus.EXPIRED;
        return true;
    }

    boolean cancelPending(Instant now, String reason) {
        if (status != BookingStatus.PENDING || expiresAt == null || !now.isBefore(expiresAt)) {
            return false;
        }
        status = BookingStatus.CANCELLED;
        cancelledAt = now;
        cancelReason = reason;
        return true;
    }

    void applyPromotion(Promotion promotion, BigDecimal discount) {
        this.promotion = promotion;
        this.promotionCode = promotion.getCode();
        this.discountAmount = BookingNightPrice.money(discount);
        this.totalPrice = this.originalPrice.subtract(this.discountAmount);
        if (totalPrice.signum() == 0) {
            status = BookingStatus.CONFIRMED;
            expiresAt = null;
        }
    }

    public Promotion getPromotion() {
        return promotion;
    }

    public String getPromotionCode() {
        return promotionCode;
    }
    public void confirmPaid(Payment payment, Instant now) {
        if (status != BookingStatus.PENDING || expiresAt == null || !now.isBefore(expiresAt)
                || confirmedPaymentId != null || payment == null || payment.getId() == null || id == null
                || !id.equals(payment.getBooking().getId()) || totalPrice.signum() <= 0
                || totalPrice.compareTo(payment.getAmount()) != 0 || !currency.equals(payment.getCurrency())
                || payment.getPaymentStatus() != Payment.PaymentStatus.SUCCESS || payment.getPaidAt() == null) {
            throw new vn.staynest.exception.ResourceConflictException(
                    "Chưa đủ điều kiện xác nhận Booking bằng payment");
        }
        confirmedPaymentId = payment.getId();
        status = BookingStatus.CONFIRMED;
        expiresAt = null;
    }

    public User getUser() {
        return user;
    }

    boolean cancelConfirmed(Instant now, String reason) {
        if (status != BookingStatus.CONFIRMED || checkInAt == null || !now.isBefore(checkInAt)) {
            return false;
        }
        status = BookingStatus.CANCELLED;
        cancelledAt = now;
        cancelReason = reason;
        return true;
    }

    public Property getProperty() {
        return property;
    }

    boolean checkIn(Instant now) {
        if (status == BookingStatus.CHECKED_IN) {
            return false;
        }
        if (status != BookingStatus.CONFIRMED || checkInAt == null || checkOutAt == null
                || now.isBefore(checkInAt) || !now.isBefore(checkOutAt)) {
            throw new vn.staynest.exception.ResourceConflictException(
                    "Chỉ check-in đơn CONFIRMED trong khoảng giờ nhận và trả phòng");
        }
        status = BookingStatus.CHECKED_IN;
        return true;
    }

    boolean complete(Instant now) {
        if (status == BookingStatus.COMPLETED) {
            return false;
        }
        if (status != BookingStatus.CHECKED_IN || checkOutAt == null || now.isBefore(checkOutAt)) {
            throw new vn.staynest.exception.ResourceConflictException("Chỉ hoàn tất đơn CHECKED_IN từ giờ trả phòng");
        }
        status = BookingStatus.COMPLETED;
        return true;
    }

    boolean noShow(Instant now) {
        if (status == BookingStatus.NO_SHOW) {
            return false;
        }
        if (status != BookingStatus.CONFIRMED || checkInAt == null || now.isBefore(checkInAt)) {
            throw new vn.staynest.exception.ResourceConflictException(
                    "Chỉ xác nhận no-show cho đơn CONFIRMED từ giờ nhận phòng");
        }
        status = BookingStatus.NO_SHOW;
        return true;
    }

    public LocalDate getCheckInDate() {
        return checkInDate;
    }

    public LocalDate getCheckOutDate() {
        return checkOutDate;
    }

    public Instant getCheckInAt() {
        return checkInAt;
    }

    public Instant getCheckOutAt() {
        return checkOutAt;
    }

    public int getAdults() {
        return adults;
    }

    public int getChildren() {
        return children;
    }

    public String getContactName() {
        return contactName;
    }

    public String getContactEmail() {
        return contactEmail;
    }

    public String getContactPhone() {
        return contactPhone;
    }

    public BigDecimal getOriginalPrice() {
        return originalPrice;
    }

    public BigDecimal getDiscountAmount() {
        return discountAmount;
    }

    public BigDecimal getTotalPrice() {
        return totalPrice;
    }

    public String getCurrency() {
        return currency;
    }

    public BookingStatus getStatus() {
        return status;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Long getConfirmedPaymentId() {
        return confirmedPaymentId;
    }

    public Instant getCancelledAt() {
        return cancelledAt;
    }

    public String getCancelReason() {
        return cancelReason;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public String getRequestHash() {
        return requestHash;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
