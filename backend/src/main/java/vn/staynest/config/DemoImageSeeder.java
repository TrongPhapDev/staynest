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
        private static final Map<String, String> DEMO_PROPERTY_COVERS = Map.of(
                        "[DEMO] Hiên Đồi Guesthouse", "hien-doi",
                        "[DEMO] Sương Mai Suites", "suong-mai",
                        "[DEMO] Căn hộ Vịnh Sớm", "vinh-som",
                        "[DEMO] Vườn Sim Retreat", "vuon-sim");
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
                if (!siteOnly) {
                        names.addAll(List.of("courtyard", "room", "lobby", "family", "bathroom"));
                        for (var name : DEMO_PROPERTY_COVERS.values())
                                if (new ClassPathResource("seed-media/" + name + ".jpg").exists())
                                        names.add(name);
                }
                for (String name : names) {
                        String filename = name
                                        + (!siteSlots.contains(name) && !DEMO_PROPERTY_COVERS.containsValue(name)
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
                                                        status -> assets.saveAndFlush(
                                                                        new MediaAsset(key, type, bytes.length, true,
                                                                                        0L))));
                }
                transaction.executeWithoutResult(
                                status -> {
                                        for (var entry : media.entrySet())
                                                if (siteSlots.contains(entry.getKey())
                                                                && !site.existsById(entry.getKey()))
                                                        site.save(new SiteMedia(entry.getKey(), entry.getValue()));
                                        if (siteOnly)
                                                return;
                                        var definitions = List.of(
                                                        new Amenity("WIFI", "Wi-Fi", "Kết nối"),
                                                        new Amenity("PARKING", "Chỗ đỗ xe", "Dịch vụ"),
                                                        new Amenity("RECEPTION", "Lễ tân", "Dịch vụ"),
                                                        new Amenity("AC", "Điều hòa", "Trong phòng"),
                                                        new Amenity(
                                                                        "PRIVATE_BATHROOM", "Phòng tắm riêng",
                                                                        "Trong phòng"),
                                                        new Amenity("DESK", "Bàn làm việc", "Trong phòng"),
                                                        new Amenity("NO_SMOKING", "Không hút thuốc", "Quy định"));
                                        for (var a : definitions)
                                                if (!amenities.existsById(a.getCode()))
                                                        amenities.save(a);
                                        for (var p : properties.findAll()) {
                                                if (!isDemoProperty(p))
                                                        continue;
                                                if (photos.findAllByProperty_IdOrderByDisplayOrderAscIdAsc(p.getId())
                                                                .isEmpty()) {
                                                        String primaryKey = switch (p.getCity() == null ? ""
                                                                        : p.getCity()) {
                                                                case "Đà Lạt" -> media.containsKey("forest") ? "forest"
                                                                                : "courtyard";
                                                                case "Đà Nẵng" ->
                                                                        media.containsKey("coast") ? "coast" : "beach";
                                                                case "Hà Nội" -> media.containsKey("lobby") ? "lobby"
                                                                                : "courtyard";
                                                                case "Hồ Chí Minh" ->
                                                                        media.containsKey("city") ? "city" : "lobby";
                                                                case "Vũng Tàu" ->
                                                                        media.containsKey("beach") ? "beach" : "coast";
                                                                default -> "courtyard";
                                                        };
                                                        var cover = DEMO_PROPERTY_COVERS.get(p.getName());
                                                        if (cover != null && media.containsKey(cover))
                                                                primaryKey = cover;
                                                        var galleryKeys = List.of(primaryKey, "lobby", "room", "family",
                                                                        "bathroom", "courtyard", "coast", "forest");
                                                        int order = 0;
                                                        for (var name : new LinkedHashSet<>(galleryKeys)) {
                                                                var asset = media.get(name);
                                                                if (asset != null) {
                                                                        photos.save(
                                                                                        new PropertyImage(
                                                                                                        p,
                                                                                                        asset,
                                                                                                        switch (name) {
                                                                                                                case "courtyard" ->
                                                                                                                        "Sân vườn thoáng mát";
                                                                                                                case "lobby" ->
                                                                                                                        "Sảnh đón khách sang trọng";
                                                                                                                case "room" ->
                                                                                                                        "Phòng ngủ tiện nghi";
                                                                                                                case "family" ->
                                                                                                                        "Phòng gia đình rộng rãi";
                                                                                                                case "bathroom" ->
                                                                                                                        "Phòng tắm hiện đại";
                                                                                                                case "city" ->
                                                                                                                        "Tầm nhìn thành phố";
                                                                                                                case "beach" ->
                                                                                                                        "Không gian ven biển";
                                                                                                                case "coast" ->
                                                                                                                        "Bờ biển xanh";
                                                                                                                case "forest" ->
                                                                                                                        "Khuôn viên xanh mát";
                                                                                                                default ->
                                                                                                                        "Không gian chỗ nghỉ";
                                                                                                        },
                                                                                                        order++));
                                                                }
                                                        }
                                                        var primaryAsset = media.get(primaryKey);
                                                        if (primaryAsset != null && p.getPrimaryImageUrl() == null) {
                                                                p.setPrimaryImage(primaryAsset.getUrl(), true);
                                                        }
                                                        p.getAmenities()
                                                                        .addAll(
                                                                                        amenities.findAllById(
                                                                                                        List.of("WIFI", "PARKING",
                                                                                                                        "RECEPTION")));
                                                }
                                        }
                                        for (var r : rooms.findAll()) {
                                                if (!isDemoProperty(r.getProperty()))
                                                        continue;
                                                if (roomPhotos
                                                                .findAllByRoomType_IdOrderByDisplayOrderAscIdAsc(
                                                                                r.getId())
                                                                .isEmpty()) {
                                                        var cover = media.get(r.getMaxAdults() > 2 ? "family" : "room");
                                                        roomPhotos.save(new RoomImage(r, cover, "Không gian phòng ngủ",
                                                                        0));
                                                        roomPhotos.save(
                                                                        new RoomImage(r, media.get("bathroom"),
                                                                                        "Phòng tắm riêng", 1));
                                                        if (r.getPrimaryImageUrl() == null)
                                                                r.setPrimaryImage(cover.getUrl(), true);
                                                        if (r.getAreaSqm() == null && r.getBedType() == null
                                                                        && r.getBedCount() == null && r.getViewDescription() == null)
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

        private static boolean isDemoProperty(Property property) {
                return property.getName() != null && property.getName().startsWith("[DEMO] ");
        }
}
