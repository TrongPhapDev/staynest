package vn.staynest.feature.rateplan;

import java.math.BigDecimal;
import java.time.Instant;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.type.SqlTypes;
import vn.staynest.feature.roomtype.RoomType;
import vn.staynest.feature.cancellationpolicy.CancellationPolicy;

@Entity
@Table(name = "rate_plans", indexes = @Index(name = "idx_rate_plans_room_status", columnList = "room_type_id,status"))
public class RatePlan {
        public enum RateStatus {
                ACTIVE, INACTIVE
        }

        @Id
        @GeneratedValue(strategy = GenerationType.IDENTITY)
        private Long id;
        @ManyToOne(fetch = FetchType.LAZY, optional = false)
        @JoinColumn(name = "room_type_id", nullable = false, updatable = false, foreignKey = @ForeignKey(name = "fk_rate_plans_room_type"))
        private RoomType roomType;
        @ManyToOne(fetch = FetchType.LAZY, optional = false)
        @JoinColumn(name = "cancellation_policy_id", nullable = false, foreignKey = @ForeignKey(name = "fk_rate_plans_policy"))
        private CancellationPolicy cancellationPolicy;
        @Column(nullable = false, length = 150)
        private String name;
        @Column(name = "is_refundable", nullable = false)
        private boolean refundable;
        @Column(name = "price_modifier_percent", nullable = false, precision = 5, scale = 2)
        @ColumnDefault("0")
        private BigDecimal priceModifierPercent = new BigDecimal("0.00");
        @Enumerated(EnumType.STRING)
        @JdbcTypeCode(SqlTypes.VARCHAR)
        @Column(nullable = false, length = 20)
        private RateStatus status;
        @Column(name = "created_at", nullable = false, updatable = false)
        private Instant createdAt;
        @Column(name = "updated_at")
        private Instant updatedAt;

        @PrePersist
        protected void onCreate() {
                createdAt = Instant.now();
                updatedAt = createdAt;
        }

        @PreUpdate
        protected void onUpdate() {
                updatedAt = Instant.now();
        }

        public Long getId() {
                return id;
        }

        public void setId(Long id) {
                this.id = id;
        }

        public RoomType getRoomType() {
                return roomType;
        }

        public void setRoomType(RoomType roomType) {
                this.roomType = roomType;
        }

        public CancellationPolicy getCancellationPolicy() {
                return cancellationPolicy;
        }

        public void setCancellationPolicy(CancellationPolicy policy) {
                this.cancellationPolicy = policy;
        }

        public String getName() {
                return name;
        }

        public void setName(String name) {
                this.name = name;
        }

        public boolean isRefundable() {
                return refundable;
        }

        public void setRefundable(boolean refundable) {
                this.refundable = refundable;
        }

        public BigDecimal getPriceModifierPercent() {
                return priceModifierPercent;
        }

        public void setPriceModifierPercent(BigDecimal percent) {
                this.priceModifierPercent = percent;
        }

        public RateStatus getStatus() {
                return status;
        }

        public void setStatus(RateStatus status) {
                this.status = status;
        }

        public Instant getCreatedAt() {
                return createdAt;
        }

        public Instant getUpdatedAt() {
                return updatedAt;
        }
}
