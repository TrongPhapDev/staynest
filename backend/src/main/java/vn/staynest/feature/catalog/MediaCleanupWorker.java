package vn.staynest.feature.catalog;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import vn.staynest.feature.user.User;

import java.time.*;

@Component
@ConditionalOnProperty(name = "app.media.cleanup.enabled", havingValue = "true")
public class MediaCleanupWorker {
    private final MediaAssetRepository assets;
    private final MediaCleanupService cleanup;
    private final ObjectStorage storage;
    private final Clock clock;
    private final long graceHours;
    private final int batch;

    public MediaCleanupWorker(
            MediaAssetRepository assets,
            MediaCleanupService cleanup,
            ObjectStorage storage,
            Clock clock,
            @Value("${app.media.cleanup.grace-hours:24}") long graceHours,
            @Value("${app.media.cleanup.batch-size:20}") int batch) {
        if (graceHours < 1 || batch < 1 || batch > 100)
            throw new IllegalArgumentException("Invalid media cleanup settings");
        this.assets = assets;
        this.cleanup = cleanup;
        this.storage = storage;
        this.clock = clock;
        this.graceHours = graceHours;
        this.batch = batch;
    }

    @Scheduled(
            fixedDelayString = "${app.media.cleanup.delay-ms:3600000}",
            initialDelayString = "${app.media.cleanup.initial-delay-ms:60000}")
    public void run() {
        Specification<MediaAsset> orphan =
                (root, query, cb) -> {
                    var eligible =
                            cb.or(
                                    cb.isTrue(root.get("deleting")),
                                    cb.lessThanOrEqualTo(
                                            root.get("createdAt"),
                                            clock.instant().minus(Duration.ofHours(graceHours))));
                    for (Class<?> kind :
                            java.util.List.of(
                                    PropertyImage.class,
                                    RoomImage.class,
                                    SiteMedia.class,
                                    User.class)) {
                        var sub = query.subquery(Long.class);
                        var ref = sub.from(kind);
                        sub.select(cb.literal(1L))
                                .where(
                                        cb.equal(
                                                ref.get(kind == User.class ? "avatar" : "asset")
                                                        .get("id"),
                                                root.get("id")));
                        eligible = cb.and(eligible, cb.not(cb.exists(sub)));
                    }
                    for (Class<?> kind :
                            java.util.List.of(
                                    vn.staynest.feature.property.Property.class,
                                    vn.staynest.feature.roomtype.RoomType.class)) {
                        var sub = query.subquery(Long.class);
                        var cover = sub.from(kind);
                        sub.select(cb.literal(1L))
                                .where(
                                        cb.equal(
                                                cover.get("primaryImageUrl"),
                                                cb.concat(
                                                        "/api/v1/media/",
                                                        root.get("id").as(String.class))));
                        eligible = cb.and(eligible, cb.not(cb.exists(sub)));
                    }
                    return eligible;
                };
        for (var asset :
                assets.findAll(orphan, PageRequest.of(0, batch, Sort.by("id"))).getContent()) {
            try {
                String key = cleanup.reserve(asset.getId(), graceHours);
                if (key != null) {
                    storage.delete(key);
                    cleanup.complete(asset.getId());
                }
            } catch (RuntimeException ex) {
                org.slf4j.LoggerFactory.getLogger(getClass())
                        .warn("Media cleanup deferred for asset {}", asset.getId());
            }
        }
    }
}
