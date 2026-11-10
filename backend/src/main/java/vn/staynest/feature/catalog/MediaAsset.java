package vn.staynest.feature.catalog;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(
        name = "media_assets",
        indexes=@Index(name="idx_media_cleanup_created",columnList="created_at,id"),
        uniqueConstraints =
                @UniqueConstraint(name = "uk_media_object_key", columnNames = "object_key"))
public class MediaAsset {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "object_key", nullable = false, length = 200)
    private String objectKey;

    @Column(nullable = false, length = 60)
    private String contentType;

    @Column(nullable = false)
    private long byteSize;

    @Column(nullable = false)
    private boolean illustrative;

    @Column(nullable=false)
    @org.hibernate.annotations.ColumnDefault("false")
    private boolean deleting;
    public boolean isDeleting(){return deleting;}
    public void markDeleting(){deleting=true;}
    public Instant getCreatedAt(){return createdAt;}

    @Column(nullable = false)
    private Long uploadedBy;

    @Column(nullable = false)
    private Instant createdAt;

    protected MediaAsset() {}

    public MediaAsset(String key, String type, long size, boolean illustrative, Long userId) {
        this.objectKey = key;
        this.contentType = type;
        this.byteSize = size;
        this.illustrative = illustrative;
        this.uploadedBy = userId;
        this.createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public String getObjectKey() {
        return objectKey;
    }

    public String getContentType() {
        return contentType;
    }

    public long getByteSize() {
        return byteSize;
    }

    public boolean isIllustrative() {
        return illustrative;
    }

    public Long getUploadedBy() {
        return uploadedBy;
    }

    public String getUrl() {
        return "/api/v1/media/" + id;
    }
}
