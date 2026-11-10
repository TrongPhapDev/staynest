package vn.staynest.feature.catalog;

import jakarta.persistence.*;

@Entity
@Table(name = "site_media")
public class SiteMedia {
    @Id
    @Column(length = 40)
    private String slot;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "asset_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_site_media_asset"))
    private MediaAsset asset;

    protected SiteMedia() {}

    public SiteMedia(String slot, MediaAsset asset) {
        this.slot = slot;
        this.asset = asset;
    }

    public String getSlot() {
        return slot;
    }

    public MediaAsset getAsset() {
        return asset;
    }
}
