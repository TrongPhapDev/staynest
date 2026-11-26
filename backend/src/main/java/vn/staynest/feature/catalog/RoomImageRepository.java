package vn.staynest.feature.catalog;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RoomImageRepository extends JpaRepository<RoomImage, Long> {
    @EntityGraph(attributePaths = "asset")
    List<RoomImage> findAllByRoomType_IdOrderByDisplayOrderAscIdAsc(Long id);

    boolean existsByAsset_Id(Long id);
    boolean existsByAsset_IdAndRoomType_Property_IdNot(Long assetId, Long propertyId);

    boolean existsByAsset_IdAndRoomType_Property_EverPublishedTrue(Long id);

    boolean existsByRoomType_Property_IdAndAsset_Id(Long propertyId, Long assetId);

    void deleteAllByRoomType_Id(Long id);
}
