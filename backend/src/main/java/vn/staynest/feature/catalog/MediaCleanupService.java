package vn.staynest.feature.catalog;

import jakarta.persistence.EntityManager;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

import vn.staynest.feature.user.UserRepository;

import java.time.*;

@Service
public class MediaCleanupService {
    private final MediaAssetRepository assets;
    private final PropertyImageRepository properties;
    private final RoomImageRepository rooms;
    private final SiteMediaRepository site;
    private final UserRepository users;
    private final EntityManager em;
    private final Clock clock;
    private final vn.staynest.feature.property.PropertyRepository covers;
    private final vn.staynest.feature.roomtype.RoomTypeRepository roomCovers;

    public MediaCleanupService(
            MediaAssetRepository assets,
            PropertyImageRepository properties,
            RoomImageRepository rooms,
            SiteMediaRepository site,
            UserRepository users,
            EntityManager em,
            Clock clock,
            vn.staynest.feature.property.PropertyRepository covers,
            vn.staynest.feature.roomtype.RoomTypeRepository roomCovers) {
        this.covers = covers;
        this.roomCovers = roomCovers;
        this.assets = assets;
        this.properties = properties;
        this.rooms = rooms;
        this.site = site;
        this.users = users;
        this.em = em;
        this.clock = clock;
    }

    private boolean used(Long id) {
        return covers.existsByPrimaryImageUrl("/api/v1/media/" + id)
                || roomCovers.existsByPrimaryImageUrl("/api/v1/media/" + id)
                || properties.existsByAsset_Id(id)
                || rooms.existsByAsset_Id(id)
                || site.existsByAsset_Id(id)
                || users.existsByAvatar_Id(id);
    }

    @Transactional(
            propagation = Propagation.REQUIRES_NEW,
            isolation = Isolation.READ_COMMITTED,
            timeout = 15)
    public String reserve(Long id, long graceHours) {
        var asset = assets.findLockedById(id).orElse(null);
        if (asset == null) return null;
        em.refresh(asset, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
        if (used(id)
                || (!asset.isDeleting()
                        && asset.getCreatedAt()
                                .isAfter(clock.instant().minus(Duration.ofHours(graceHours)))))
            return null;
        asset.markDeleting();
        assets.flush();
        return asset.getObjectKey();
    }

    @Transactional(
            propagation = Propagation.REQUIRES_NEW,
            isolation = Isolation.READ_COMMITTED,
            timeout = 15)
    public void complete(Long id) {
        var asset = assets.findLockedById(id).orElse(null);
        if (asset == null) return;
        em.refresh(asset, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
        if (asset.isDeleting() && !used(id)) {
            assets.delete(asset);
            assets.flush();
        }
    }
}
