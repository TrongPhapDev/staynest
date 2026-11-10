package vn.staynest.feature.promotion;

import jakarta.persistence.*;

import org.hibernate.annotations.Check;

import vn.staynest.exception.*;

import java.math.*;
import java.time.*;

@Entity
@Table(
        name = "promotions",
        uniqueConstraints = @UniqueConstraint(name = "uk_promotions_code", columnNames = "code"))
@Check(
        constraints =
                "value > 0 and (type <> 'PERCENT' or value <= 100) and (max_discount_amount is null"
                    + " or max_discount_amount >= 0) and valid_to >= valid_from and used_count >= 0"
                    + " and (usage_limit is null or (usage_limit >= 1 and used_count <="
                    + " usage_limit)) and type in ('PERCENT','FIXED_AMOUNT') and status in"
                    + " ('ACTIVE','INACTIVE') and min_booking_amount >= 0")
public class Promotion {
    public enum Type {
        PERCENT,
        FIXED_AMOUNT
    }

    public enum Status {
        ACTIVE,
        INACTIVE
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 50, updatable = false)
    private String code;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Type type;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal value;

    @Column(name = "max_discount_amount", precision = 15, scale = 0)
    private BigDecimal maxDiscountAmount;

    @Column(name="min_booking_amount",nullable=false,precision=15,scale=0)
    @org.hibernate.annotations.ColumnDefault("0")
    private BigDecimal minBookingAmount=BigDecimal.ZERO;
    public BigDecimal getMinBookingAmount(){return minBookingAmount;}

    @Column(name = "valid_from", nullable = false)
    private LocalDate validFrom;

    @Column(name = "valid_to", nullable = false)
    private LocalDate validTo;

    @Column(name = "usage_limit")
    private Integer usageLimit;

    @Column(name = "used_count", nullable = false)
    private int usedCount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Promotion() {}

    static Promotion create(String code) {
        var row = new Promotion();
        row.code = code;
        return row;
    }

    void revise(Type type,BigDecimal value,BigDecimal cap,LocalDate from,LocalDate to,Integer limit,Status status){
        revise(type,value,cap,from,to,limit,status,BigDecimal.ZERO);
    }
    void revise(
            Type type,
            BigDecimal value,
            BigDecimal cap,
            LocalDate from,
            LocalDate to,
            Integer limit,
            Status status,BigDecimal minimum) {
        this.minBookingAmount=minimum;
        if (limit != null && limit < usedCount)
            throw new ResourceConflictException("Giới hạn thấp hơn số lượt đã sử dụng");
        this.type = type;
        this.value = value;
        this.maxDiscountAmount = cap;
        validFrom = from;
        validTo = to;
        usageLimit = limit;
        this.status = status;
    }

    public BigDecimal discount(BigDecimal original, LocalDate today) {
        if (original == null || original.signum() < 0 || original.scale() > 0)
            throw new InvalidRequestException("Tổng tiền VND không hợp lệ");
        if(original.compareTo(minBookingAmount)<0)throw new ResourceConflictException("Tổng đơn chưa đạt mức tối thiểu của mã giảm giá");
        if (status != Status.ACTIVE || today.isBefore(validFrom) || today.isAfter(validTo))
            throw new ResourceConflictException("Mã giảm giá không còn hiệu lực");
        if (usageLimit != null && usedCount >= usageLimit)
            throw new ResourceConflictException("Mã giảm giá đã hết lượt sử dụng");
        BigDecimal amount =
                type == Type.PERCENT
                        ? original.multiply(value)
                                .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP)
                        : value.setScale(0, RoundingMode.HALF_UP);
        if (type == Type.PERCENT && maxDiscountAmount != null)
            amount = amount.min(maxDiscountAmount);
        return amount.min(original).setScale(0, RoundingMode.HALF_UP);
    }

    public void reserve() {
        if (usedCount == Integer.MAX_VALUE || usageLimit != null && usedCount >= usageLimit)
            throw new ResourceConflictException("Mã giảm giá đã hết lượt");
        usedCount++;
    }

    public void release() {
        if (usedCount <= 0)
            throw new ResourceConflictException("Số lượt mã giảm giá không nhất quán");
        usedCount--;
    }

    @PrePersist
    void insert() {
        createdAt = Instant.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    void update() {
        updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public Type getType() {
        return type;
    }

    public BigDecimal getValue() {
        return value;
    }

    public BigDecimal getMaxDiscountAmount() {
        return maxDiscountAmount;
    }

    public LocalDate getValidFrom() {
        return validFrom;
    }

    public LocalDate getValidTo() {
        return validTo;
    }

    public Integer getUsageLimit() {
        return usageLimit;
    }

    public int getUsedCount() {
        return usedCount;
    }

    public Status getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
