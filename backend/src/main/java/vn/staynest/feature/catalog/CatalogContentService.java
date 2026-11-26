package vn.staynest.feature.catalog;

import jakarta.persistence.EntityManager;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import vn.staynest.exception.*;
import vn.staynest.feature.booking.BookingReadAccess;
import vn.staynest.feature.partneraccount.*;
import vn.staynest.feature.property.*;
import vn.staynest.feature.roomtype.*;
import vn.staynest.feature.user.User;

import java.math.BigDecimal;
import java.util.*;

@Service
@Transactional(readOnly = true)
public class CatalogContentService {
    public record Photo(Long id, String url, String caption, boolean illustrative) {}

    public record Facility(String code, String label, String category) {}

    public record RoomContent(
            Long id,
            String name,
            BigDecimal areaSqm,
            String bedType,
            Integer bedCount,
            String viewDescription,
            List<Facility> amenities,
            List<Photo> photos) {}

    public record Experience(
            List<Photo> photos, List<Facility> amenities, List<RoomContent> rooms) {}

    public record PhotoInput(
            @NotNull @Positive Long assetId, @NotBlank @Size(max = 200) String caption) {}

    public record ContentInput(
            @NotNull @Size(max = 20) List<@Valid PhotoInput> photos,
            @NotNull @Size(max = 30) Set<@NotBlank String> amenities,
            @DecimalMin("1") @DecimalMax("9999") BigDecimal areaSqm,
            @Size(max = 50) String bedType,
            @Min(1) @Max(20) Integer bedCount,
            @Size(max = 100) String viewDescription) {}

    private final PropertyRepository properties;
    private final PartnerRepository partners;
    private final RoomTypeRepository rooms;
    private final PropertyImageRepository images;
    private final RoomImageRepository roomImages;
    private final AmenityRepository amenities;
    private final MediaAssetRepository assets;
    private final BookingReadAccess access;
    private final SiteMediaRepository site;
    private final EntityManager em;
    private final vn.staynest.feature.user.UserRepository users;

    public CatalogContentService(
            PropertyRepository properties,
            PartnerRepository partners,
            RoomTypeRepository rooms,
            PropertyImageRepository images,
            RoomImageRepository roomImages,
            AmenityRepository amenities,
            MediaAssetRepository assets,
            BookingReadAccess access,
            SiteMediaRepository site,
            EntityManager em, vn.staynest.feature.user.UserRepository users) {
        this.users=users;
        this.properties = properties;
        this.partners = partners;
        this.rooms = rooms;
        this.images = images;
        this.roomImages = roomImages;
        this.amenities = amenities;
        this.assets = assets;
        this.access = access;
        this.site = site;
        this.em = em;
    }

    public Experience read(Long id, boolean manage) {
        var property = properties.findById(id).orElseThrow(this::missing);
        if (manage) checkOwner(access.actor(false), property);
        else requirePublic(property);
        var roomList =
                rooms.findAllByProperty_Id(id, org.springframework.data.domain.Pageable.unpaged())
                        .getContent();
        return new Experience(
                images.findAllByProperty_IdOrderByDisplayOrderAscIdAsc(id).stream()
                        .map(i -> photo(i.getAsset(), i.getCaption()))
                        .toList(),
                facilities(property.getAmenities()),
                roomList.stream()
                        .filter(r -> manage || r.getStatus() == RoomType.RoomStatus.ACTIVE)
                        .map(
                                r ->
                                        new RoomContent(
                                                r.getId(),
                                                r.getName(),
                                                r.getAreaSqm(),
                                                r.getBedType(),
                                                r.getBedCount(),
                                                r.getViewDescription(),
                                                facilities(r.getAmenities()),
                                                roomImages
                                                        .findAllByRoomType_IdOrderByDisplayOrderAscIdAsc(
                                                                r.getId())
                                                        .stream()
                                                        .map(
                                                                i ->
                                                                        photo(
                                                                                i.getAsset(),
                                                                                i.getCaption()))
                                                        .toList()))
                        .toList());
    }

    public List<Facility> facilities() {
        return facilities(amenities.findAll());
    }

    @Transactional
    public void update(Long propertyId, Long roomId, ContentInput input) {
        var actor = access.actor(true);
        var property = properties.findById(propertyId).orElseThrow(this::missing);
        checkOwner(actor, property);
        partners.findLockedById(property.getPartner().getId()).orElseThrow(this::missing);
        em.refresh(property.getPartner());
        property = properties.findLockedById(propertyId).orElseThrow(this::missing);
        em.refresh(property);
        checkOwner(actor, property);
        var selectedAmenities = amenities.findAllById(input.amenities());
        if (selectedAmenities.size() != input.amenities().size())
            throw new InvalidRequestException("Tiện nghi không hợp lệ");
        if (input.photos().stream().map(PhotoInput::assetId).distinct().count()
                != input.photos().size())
            throw new InvalidRequestException("Không được chọn trùng ảnh");
        var selectedAssets =
                input.photos().stream()
                        .sorted(java.util.Comparator.comparing(PhotoInput::assetId))
                        .map(p -> assets.findLockedById(p.assetId()).orElseThrow(this::missing))
                        .toList();
        for (var asset : selectedAssets) {
            em.refresh(asset,jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
            if(asset.isDeleting()) throw missing();
            if (images.existsByAsset_IdAndProperty_IdNot(asset.getId(), propertyId)
                    || roomImages.existsByAsset_IdAndRoomType_Property_IdNot(asset.getId(), propertyId))
                throw new InvalidRequestException("Ảnh đã thuộc chỗ nghỉ khác");
            if (!actor.getId().equals(asset.getUploadedBy())
                    && actor.getRole() != User.UserRole.ADMIN
                    && !images.existsByProperty_IdAndAsset_Id(propertyId, asset.getId())
                    && !roomImages.existsByRoomType_Property_IdAndAsset_Id(
                            propertyId, asset.getId())) throw missing();
        }
        var byId=selectedAssets.stream().collect(java.util.stream.Collectors.toMap(MediaAsset::getId,java.util.function.Function.identity()));
        selectedAssets=input.photos().stream().map(p->byId.get(p.assetId())).toList();
        if (roomId == null) {
            images.deleteAllByProperty_Id(propertyId);
            images.flush();
            for (int i = 0; i < selectedAssets.size(); i++)
                images.save(
                        new PropertyImage(
                                property,
                                selectedAssets.get(i),
                                input.photos().get(i).caption().trim(),
                                i));
            property.getAmenities().clear();
            property.getAmenities().addAll(selectedAmenities);
            property.setPrimaryImage(
                    selectedAssets.isEmpty() ? null : selectedAssets.getFirst().getUrl(),
                    !selectedAssets.isEmpty() && selectedAssets.getFirst().isIllustrative());
        } else {
            var room = rooms.findLockedById(roomId).orElseThrow(this::missing);
            em.refresh(room);
            if (!room.getProperty().getId().equals(propertyId)) throw missing();
            roomImages.deleteAllByRoomType_Id(roomId);
            roomImages.flush();
            for (int i = 0; i < selectedAssets.size(); i++)
                roomImages.save(
                        new RoomImage(
                                room,
                                selectedAssets.get(i),
                                input.photos().get(i).caption().trim(),
                                i));
            room.getAmenities().clear();
            room.getAmenities().addAll(selectedAmenities);
            room.updateDetails(
                    input.areaSqm(),
                    clean(input.bedType()),
                    input.bedCount(),
                    clean(input.viewDescription()));
            room.setPrimaryImage(
                    selectedAssets.isEmpty() ? null : selectedAssets.getFirst().getUrl(),
                    !selectedAssets.isEmpty() && selectedAssets.getFirst().isIllustrative());
        }
    }

    public MediaAsset visibleAsset(Long id) {
        var asset = assets.findById(id).orElseThrow(this::missing);
        if(asset.isDeleting()) throw missing();
        if (users.existsByAvatar_IdAndStatus(id,User.UserStatus.ACTIVE) || site.existsByAsset_Id(id)
                || images.existsByAsset_IdAndProperty_EverPublishedTrue(id)
                || roomImages.existsByAsset_IdAndRoomType_Property_EverPublishedTrue(id))
            return asset;
        var authentication =
                org.springframework.security.core.context.SecurityContextHolder.getContext()
                        .getAuthentication();
        if (authentication != null
                && authentication.isAuthenticated()
                && !(authentication
                        instanceof
                        org.springframework.security.authentication.AnonymousAuthenticationToken)) {
            var actor = access.actor(false);
            if (actor.getRole() == User.UserRole.ADMIN
                    || actor.getId().equals(asset.getUploadedBy())) return asset;
        }
        throw missing();
    }

    public static Photo photo(MediaAsset asset, String caption) {
        return new Photo(asset.getId(), asset.getUrl(), caption, asset.isIllustrative());
    }

    private List<Facility> facilities(Collection<Amenity> source) {
        return source.stream()
                .sorted(Comparator.comparing(Amenity::getCategory).thenComparing(Amenity::getCode))
                .map(a -> new Facility(a.getCode(), a.getLabel(), a.getCategory()))
                .toList();
    }

    private String clean(String value) {
        return value == null ? null : value.trim();
    }

    public void requirePublic(Property property) {
        if (property.getStatus() != Property.PropertyStatus.ACTIVE
                || property.getPartner().getStatus() != Partner.PartnerStatus.ACTIVE)
            throw missing();
    }

    private void checkOwner(User actor, Property property) {
        if (actor.getRole() == User.UserRole.ADMIN) return;
        if (actor.getRole() != User.UserRole.PARTNER
                || !actor.getId().equals(property.getPartner().getUserId())) throw missing();
        if (property.getPartner().getStatus() != Partner.PartnerStatus.ACTIVE)
            throw new AccessDeniedException("Partner chưa hoạt động");
    }

    private ResourceNotFoundException missing() {
        return new ResourceNotFoundException("Không tìm thấy nội dung chỗ nghỉ");
    }
}
