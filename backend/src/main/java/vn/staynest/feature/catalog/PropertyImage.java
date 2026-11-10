package vn.staynest.feature.catalog;

import jakarta.persistence.*;

import vn.staynest.feature.property.Property;

@Entity
@Table(
        name = "property_images",
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uk_property_image_asset",
                        columnNames = {"property_id", "asset_id"}))
public class PropertyImage {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "property_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_propertyimage_owner"))
    private Property property;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "asset_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_propertyimage_asset"))
    private MediaAsset asset;

    @Column(nullable = false, length = 200)
    private String caption;

    @Column(nullable = false)
    private int displayOrder;

    protected PropertyImage() {}

    public PropertyImage(Property owner, MediaAsset asset, String caption, int order) {
        this.property = owner;
        this.asset = asset;
        this.caption = caption;
        this.displayOrder = order;
    }

    public Long getId() {
        return id;
    }

    public MediaAsset getAsset() {
        return asset;
    }

    public String getCaption() {
        return caption;
    }

    public int getDisplayOrder() {
        return displayOrder;
    }

    public Property getProperty() {
        return property;
    }
}
