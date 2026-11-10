package vn.staynest.feature.auth;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "refresh_tokens",
        indexes =
                @jakarta.persistence.Index(
                        name = "idx_refresh_user_family",
                        columnList = "user_id,family_id"))
public class RefreshToken {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "token_hash", nullable = false, unique = true, length = 64)
    private String tokenHash;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "family_id", length = 64, updatable = false)
    private String familyId;

    @Column(name = "expires_at", nullable = false, updatable = false)
    @org.hibernate.annotations.JdbcType(org.hibernate.type.descriptor.jdbc.LocalDateTimeJdbcType.class)
    private LocalDateTime expiresAt;

    @Column(name = "timestamps_utc", nullable = false, updatable = false)
    @org.hibernate.annotations.ColumnDefault("false")
    private boolean timestampsUtc;

    public boolean isTimestampsUtc() {
        return timestampsUtc;
    }

    public java.time.Instant expiresAtInstant(java.time.ZoneId legacyZone) {
        return expiresAt.atZone(timestampsUtc ? java.time.ZoneOffset.UTC : legacyZone).toInstant();
    }

    public void stampUtc(java.time.Instant created, java.time.Instant expires) {
        if (id != null) throw new IllegalStateException("Token timestamps are immutable");
        timestampsUtc = true;
        createdAt = LocalDateTime.ofInstant(created, java.time.ZoneOffset.UTC);
        expiresAt = LocalDateTime.ofInstant(expires, java.time.ZoneOffset.UTC);
    }

    @Column(name = "revoked", nullable = false)
    private Boolean revoked = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    @org.hibernate.annotations.JdbcType(org.hibernate.type.descriptor.jdbc.LocalDateTimeJdbcType.class)
    private LocalDateTime createdAt;

    public RefreshToken() {}

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) this.createdAt = LocalDateTime.now();
        if (familyId == null) familyId = java.util.UUID.randomUUID().toString();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public void setTokenHash(String tokenHash) {
        this.tokenHash = tokenHash;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getFamilyId() {
        return familyId;
    }

    public void setFamilyId(String familyId) {
        this.familyId = familyId;
    }

    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(LocalDateTime expiresAt) {
        this.expiresAt = expiresAt;
    }

    public Boolean getRevoked() {
        return revoked;
    }

    public void setRevoked(Boolean revoked) {
        this.revoked = revoked;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
