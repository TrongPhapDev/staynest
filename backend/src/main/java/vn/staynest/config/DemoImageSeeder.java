package vn.staynest.config;

import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import vn.staynest.feature.catalog.*;
import vn.staynest.feature.property.*;
import vn.staynest.feature.roomtype.*;

import java.math.BigDecimal;
import java.util.*;

@Component
@ConditionalOnProperty(name = "app.media.seed", havingValue = "true")
public class DemoImageSeeder implements ApplicationRunner {
    private final ObjectStorage storage;
    private final MediaAssetRepository assets;
    private final PropertyRepository properties;
    private final RoomTypeRepository rooms;
    private final PropertyImageRepository photos;
    private final RoomImageRepository roomPhotos;
    private final AmenityRepository amenities;
    private final SiteMediaRepository site;
    private final TransactionTemplate transaction;

    @org.springframework.beans.factory.annotation.Value("${app.media.seed-site-only:false}")
    private boolean siteOnly;

    public DemoImageSeeder(
            ObjectStorage storage,
            MediaAssetRepository assets,
            PropertyRepository properties,
            RoomTypeRepository rooms,
            PropertyImageRepository photos,
            RoomImageRepository roomPhotos,
            AmenityRepository amenities,
            SiteMediaRepository site,
            PlatformTransactionManager manager) {
        this.storage = storage;
        this.assets = assets;
        this.properties = properties;
        this.rooms = rooms;
        this.photos = photos;
        this.roomPhotos = roomPhotos;
        this.amenities = amenities;
        this.site = site;
        transaction = new TransactionTemplate(manager);
    }

    public void run(ApplicationArguments args) throws Exception {
        var media = new LinkedHashMap<String, MediaAsset>();
        var siteSlots = List.of("beach", "city", "coast", "dalat", "danang", "forest", "hanoi", "vungtau");
        var names = new ArrayList<>(siteSlots);
        if (!siteOnly) names.addAll(List.of("courtyard", "room", "lobby", "family", "bathroom"));
        for (String name : names) {
            String filename =
                    name
                            + (List.of("courtyard", "room", "lobby", "family", "bathroom")
                                            .contains(name)
                                    ? ".webp"
                                    : ".jpg");
            String key = "seed/v1/" + filename;
            var existing = assets.findByObjectKey(key);
            if (existing.isPresent()) {
                media.put(name, existing.get());
                continue;
            }
            byte[] bytes = new ClassPathResource("seed-media/" + filename).getContentAsByteArray();
            String type = ImageValidation.contentType(bytes);
            storage.put(key, bytes, type);
            media.put(
                    name,
                    transaction.execute(
                            status ->
                                    assets.saveAndFlush(
                                            new MediaAsset(key, type, bytes.length, true, 0L))));
        }
        transaction.executeWithoutResult(
                status -> {
                    for (var entry : media.entrySet())
                        if (siteSlots.contains(entry.getKey()) && !site.existsById(entry.getKey()))
                            site.save(new SiteMedia(entry.getKey(), entry.getValue()));
                    if (siteOnly) return;
                    var definitions =
                            List.of(
                                    new Amenity("WIFI", "Wi-Fi", "Kết nối"),
                                    new Amenity("PARKING", "Chỗ đỗ xe", "Dịch vụ"),
                                    new Amenity("RECEPTION", "Lễ tân", "Dịch vụ"),
                                    new Amenity("AC", "Điều hòa", "Trong phòng"),
                                    new Amenity(
                                            "PRIVATE_BATHROOM", "Phòng tắm riêng", "Trong phòng"),
                                    new Amenity("DESK", "Bàn làm việc", "Trong phòng"),
                                    new Amenity("NO_SMOKING", "Không hút thuốc", "Quy định"));
                    for (var a : definitions)
                        if (!amenities.existsById(a.getCode())) amenities.save(a);
                    for (var p : properties.findAll()) {
                        if (p.getName() == null || !p.getName().startsWith("[DEMO] ")) continue;
                        if (photos.findAllByProperty_IdOrderByDisplayOrderAscIdAsc(p.getId())
                                .isEmpty()) {
                            int order = 0;
                            for (var name :
                                    List.of("courtyard", "lobby", "room", "family", "bathroom"))
                                photos.save(
                                        new PropertyImage(
                                                p,
                                                media.get(name),
                                                switch (name) {
                                                    case "courtyard" -> "Sân vườn";
                                                    case "lobby" -> "Sảnh đón khách";
                                                    case "room" -> "Phòng ngủ";
                                                    case "family" -> "Phòng hai giường";
                                                    default -> "Phòng tắm";
                                                },
                                                order++));
                            p.setPrimaryImage(media.get("courtyard").getUrl(), true);
                            p.getAmenities()
                                    .addAll(
                                            amenities.findAllById(
                                                    List.of("WIFI", "PARKING", "RECEPTION")));
                        }
                    }
                    for (var r : rooms.findAll()) {
                        if (r.getProperty().getName() == null
                                || !r.getProperty().getName().startsWith("[DEMO] ")) continue;
                        if (roomPhotos
                                .findAllByRoomType_IdOrderByDisplayOrderAscIdAsc(r.getId())
                                .isEmpty()) {
                            var cover = media.get(r.getMaxAdults() > 2 ? "family" : "room");
                            roomPhotos.save(new RoomImage(r, cover, "Không gian phòng ngủ", 0));
                            roomPhotos.save(
                                    new RoomImage(r, media.get("bathroom"), "Phòng tắm riêng", 1));
                            r.setPrimaryImage(cover.getUrl(), true);
                            r.updateDetails(
                                    new BigDecimal(r.getMaxAdults() > 2 ? "36" : "24"),
                                    r.getMaxAdults() > 2 ? "Giường đôi" : "Giường lớn",
                                    r.getMaxAdults() > 2 ? 2 : 1,
                                    "Hướng vườn");
                            r.getAmenities()
                                    .addAll(
                                            amenities.findAllById(
                                                    List.of(
                                                            "WIFI",
                                                            "AC",
                                                            "PRIVATE_BATHROOM",
                                                            "DESK",
                                                            "NO_SMOKING")));
                        }
                    }
                });
    }
}
