package vn.staynest.feature.catalog;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PropertyImageRepository extends JpaRepository<PropertyImage, Long> {
    @EntityGraph(attributePaths = "asset")
    List<PropertyImage> findAllByProperty_IdOrderByDisplayOrderAscIdAsc(Long id);

    boolean existsByAsset_Id(Long id);
    boolean existsByAsset_IdAndProperty_IdNot(Long assetId, Long propertyId);

    boolean existsByAsset_IdAndProperty_EverPublishedTrue(Long id);

    boolean existsByProperty_IdAndAsset_Id(Long propertyId, Long assetId);

    void deleteAllByProperty_Id(Long id);
}
