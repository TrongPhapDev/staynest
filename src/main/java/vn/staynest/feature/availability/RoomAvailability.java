package vn.staynest.feature.availability;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import jakarta.persistence.*;
import org.hibernate.annotations.Check;
import vn.staynest.exception.ResourceConflictException;
import vn.staynest.feature.roomtype.RoomType;

@Entity
@Table(name = "room_availability", uniqueConstraints = @UniqueConstraint(name = "uk_availability_room_date", columnNames = {
        "room_type_id", "stay_date" }))
@Check(constraints = "total_rooms >= 0 and rooms_available >= 0 and rooms_available <= total_rooms and (price_override is null or price_override >= 0)")
public class RoomAvailability {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_type_id", nullable = false, updatable = false, foreignKey = @ForeignKey(name = "fk_availability_room_type"))
    private RoomType roomType;
    @Column(name = "stay_date", nullable = false, updatable = false)
    private LocalDate stayDate;
    @Column(name = "total_rooms", nullable = false)
    private int totalRooms;
    @Column(name = "rooms_available", nullable = false)
    private int roomsAvailable;
    @Column(name = "price_override", precision = 15, scale = 0)
    private BigDecimal priceOverride;
    @Version
    @Column(nullable = false)
    private Long version;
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

       
                                                                                   
                   
       
    public void reviseCapacity(int newTotal, BigDecimal newOverride) {
        validateCapacity(newTotal);
        int reserved = totalRooms - roomsAvailable;
        totalRooms = newTotal;
        roomsAvailable = newTotal - reserved;
        priceOverride = newOverride;
    }

                                                                         
    public void validateCapacity(int newTotal) {
        if (totalRooms < 0 || roomsAvailable < 0 || roomsAvailable > totalRooms) {
            throw new ResourceConflictException("Dữ liệu tồn kho hiện tại không hợp lệ");
        }
        int reserved = totalRooms - roomsAvailable;
        if (newTotal < reserved) {
            throw new ResourceConflictException("Tổng phòng mới thấp hơn số phòng đã giữ/đặt");
        }
    }

    public Long getId() {
        return id;
    }

                                                                                
    public void reserve(int quantity) {
        if (quantity < 1 || totalRooms < 0 || roomsAvailable < quantity || roomsAvailable > totalRooms) {
            throw new vn.staynest.exception.InsufficientRoomsException("Không đủ phòng cho toàn bộ kỳ lưu trú");
        }
        roomsAvailable -= quantity;
    }

                                                                                
    public void release(int quantity) {
        if (quantity < 1 || roomsAvailable < 0 || (long) roomsAvailable + quantity > totalRooms) {
            throw new vn.staynest.exception.ResourceConflictException(
                    "Không thể hoàn tồn kho do dữ liệu không nhất quán");
        }
        roomsAvailable += quantity;
    }

    public RoomType getRoomType() {
        return roomType;
    }

    public void setRoomType(RoomType roomType) {
        this.roomType = roomType;
    }

    public LocalDate getStayDate() {
        return stayDate;
    }

    public void setStayDate(LocalDate stayDate) {
        this.stayDate = stayDate;
    }

    public int getTotalRooms() {
        return totalRooms;
    }

    public int getRoomsAvailable() {
        return roomsAvailable;
    }

    public BigDecimal getPriceOverride() {
        return priceOverride;
    }

    public Long getVersion() {
        return version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
