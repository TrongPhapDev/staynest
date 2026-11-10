package vn.staynest.feature.property;

import jakarta.persistence.*;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import vn.staynest.feature.partneraccount.Partner;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(
        name = "properties",
        indexes = {@Index(name = "idx_properties_city_status", columnList = "city,status")})
public class Property {
    @OneToMany(mappedBy = "property", cascade = CascadeType.REMOVE)
    private java.util.List<vn.staynest.feature.catalog.PropertyImage> galleryImages =
            new java.util.ArrayList<>();

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "property_amenities",
            joinColumns =
                    @JoinColumn(
                            name = "property_id",
                            foreignKey = @ForeignKey(name = "fk_property_amenity_owner")),
            inverseJoinColumns =
                    @JoinColumn(
                            name = "amenity_code",
                            foreignKey = @ForeignKey(name = "fk_property_amenity_code")))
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

    public enum PropertyType {
        HOTEL,
        HOMESTAY,
        RESORT,
        VILLA
    }

    public enum PropertyStatus {
        PENDING,
        ACTIVE,
        INACTIVE,
        REJECTED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "partner_id",
            nullable = false,
            updatable = false,
            foreignKey = @ForeignKey(name = "fk_properties_partner"))
    private Partner partner;

    @Column(name = "name", nullable = false, length = 255)
    private String name;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "property_type", nullable = false, length = 30)
    private PropertyType propertyType;

    @Column(name = "star_rating")
    private Byte starRating;

    @Column(name = "city", nullable = false, length = 100)
    private String city;

    @Column(name = "address", nullable = false, length = 500)
    private String address;

    @Column(name = "latitude", precision = 10, scale = 7)
    private BigDecimal latitude;

    @Column(name = "longitude", precision = 10, scale = 7)
    private BigDecimal longitude;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "status", nullable = false, length = 20)
    private PropertyStatus status;

    @Column(name = "moderation_note", length = 1000)
    private String moderationNote;

    @Column(name = "ever_published")
    private Boolean everPublished;

    public Boolean getEverPublished() {
        return everPublished;
    }

    public void markPublished() {
        everPublished = true;
    }

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    public Property() {}

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
        if (everPublished == null) {
            everPublished = false;
        }
        if (status == null) {
            status = PropertyStatus.PENDING;
        }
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

    public Partner getPartner() {
        return partner;
    }

    public void setPartner(Partner partner) {
        this.partner = partner;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public PropertyType getPropertyType() {
        return propertyType;
    }

    public void setPropertyType(PropertyType propertyType) {
        this.propertyType = propertyType;
    }

    public Byte getStarRating() {
        return starRating;
    }

    public void setStarRating(Byte starRating) {
        this.starRating = starRating;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public PropertyStatus getStatus() {
        return status;
    }

    public void setStatus(PropertyStatus status) {
        this.status = status;
    }

    public String getModerationNote() {
        return moderationNote;
    }

    public void setModerationNote(String moderationNote) {
        this.moderationNote = moderationNote;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public BigDecimal getLatitude() {
        return latitude;
    }

    public void setLatitude(BigDecimal latitude) {
        this.latitude = latitude;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updateAt) {
        this.updatedAt = updateAt;
    }

    public BigDecimal getLongitude() {
        return longitude;
    }

    public void setLongitude(BigDecimal longitude) {
        this.longitude = longitude;
    }
}
