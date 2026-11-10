package vn.staynest.feature.roomtype;

import jakarta.persistence.*;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import vn.staynest.feature.property.Property;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(
        name = "room_types",
        indexes =
                @Index(name = "idx_room_types_property_status", columnList = "property_id,status"))
public class RoomType {
    @OneToMany(mappedBy = "roomType", cascade = CascadeType.REMOVE)
    private java.util.List<vn.staynest.feature.catalog.RoomImage> galleryImages =
            new java.util.ArrayList<>();

    @Column(precision = 6, scale = 1)
    private java.math.BigDecimal areaSqm;

    @Column(length = 50)
    private String bedType;

    private Integer bedCount;

    @Column(length = 100)
    private String viewDescription;

    public java.math.BigDecimal getAreaSqm() {
        return areaSqm;
    }

    public String getBedType() {
        return bedType;
    }

    public Integer getBedCount() {
        return bedCount;
    }

    public String getViewDescription() {
        return viewDescription;
    }

    public void updateDetails(java.math.BigDecimal area, String bed, Integer count, String view) {
        areaSqm = area;
        bedType = bed;
        bedCount = count;
        viewDescription = view;
    }

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "room_amenities",
            joinColumns =
                    @JoinColumn(
                            name = "room_type_id",
                            foreignKey = @ForeignKey(name = "fk_roomtype_amenity_owner")),
            inverseJoinColumns =
                    @JoinColumn(
                            name = "amenity_code",
                            foreignKey = @ForeignKey(name = "fk_roomtype_amenity_code")))
    private java.util.Set<vn.staynest.feature.catalog.Amenity> amenities =
            new java.util.LinkedHashSet<>();

    public java.util.Set<vn.staynest.feature.catalog.Amenity> getAmenities() {
        return amenities;
    }

    @Column(name = "primary_image_url", length = 500)
    private String primaryImageUrl;

    @Column(name = "primary_image_ai")
    private Boolean primaryImageAi;

    public String getPrimaryImageUrl() {
        return primaryImageUrl;
    }

    public boolean isPrimaryImageAi() {
        return Boolean.TRUE.equals(primaryImageAi);
    }

    public void setPrimaryImage(String url, boolean ai) {
        primaryImageUrl = url;
        primaryImageAi = ai;
    }

    public enum RoomStatus {
        ACTIVE,
        INACTIVE
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "property_id",
            nullable = false,
            updatable = false,
            foreignKey = @ForeignKey(name = "fk_room_types_property"))
    private Property property;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "max_adults", nullable = false)
    private int maxAdults;

    @Column(name = "max_children", nullable = false)
    private int maxChildren;

    @Column(name = "base_price", nullable = false, precision = 15, scale = 0)
    private BigDecimal basePrice;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private RoomStatus status;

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

    public Property getProperty() {
        return property;
    }

    public void setProperty(Property property) {
        this.property = property;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public int getMaxAdults() {
        return maxAdults;
    }

    public void setMaxAdults(int maxAdults) {
        this.maxAdults = maxAdults;
    }

    public int getMaxChildren() {
        return maxChildren;
    }

    public void setMaxChildren(int maxChildren) {
        this.maxChildren = maxChildren;
    }

    public BigDecimal getBasePrice() {
        return basePrice;
    }

    public void setBasePrice(BigDecimal basePrice) {
        this.basePrice = basePrice;
    }

    public RoomStatus getStatus() {
        return status;
    }

    public void setStatus(RoomStatus status) {
        this.status = status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
