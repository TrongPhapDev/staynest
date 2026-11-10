package vn.staynest.feature.catalog;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface MediaAssetRepository extends JpaRepository<MediaAsset, Long>, org.springframework.data.jpa.repository.JpaSpecificationExecutor<MediaAsset> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    Optional<MediaAsset> findLockedById(Long id);

    boolean existsByUploadedBy(Long userId);

    Optional<MediaAsset> findByObjectKey(String key);
}
