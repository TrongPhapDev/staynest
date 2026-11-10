package vn.staynest.feature.catalog;

import org.springframework.data.jpa.repository.*;

import java.util.List;

public interface SiteMediaRepository extends JpaRepository<SiteMedia, String> {
    @Override
    @EntityGraph(attributePaths = "asset")
    List<SiteMedia> findAll();

    boolean existsByAsset_Id(Long id);
}
