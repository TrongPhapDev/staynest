package vn.staynest.feature.catalog;

import jakarta.persistence.*;

import vn.staynest.feature.roomtype.RoomType;

@Entity
@Table(
        name = "room_images",
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uk_roomType_image_asset",
                        columnNames = {"room_type_id", "asset_id"}))
public class RoomImage {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "room_type_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_roomimage_owner"))
    private RoomType roomType;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "asset_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_roomimage_asset"))
    private MediaAsset asset;

    @Column(nullable = false, length = 200)
    private String caption;

    @Column(nullable = false)
    private int displayOrder;

    protected RoomImage() {}

    public RoomImage(RoomType owner, MediaAsset asset, String caption, int order) {
        this.roomType = owner;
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

    public RoomType getRoomType() {
        return roomType;
    }
}
