package vn.staynest.feature.property;

import jakarta.persistence.EntityManager;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.staynest.dto.ResultPageDTO;
import vn.staynest.exception.InvalidRequestException;
import vn.staynest.exception.ResourceNotFoundException;
import vn.staynest.feature.catalog.MediaAsset;
import vn.staynest.feature.partneraccount.Partner;
import vn.staynest.feature.property.dto.PropertyPublicResponse;
import vn.staynest.feature.property.dto.PropertyTopResponse;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

@Service
public class PropertyCatalogService {
    private final PropertyRepository propertyRepository;
    private final EntityManager em;

    public PropertyCatalogService(PropertyRepository propertyRepository, EntityManager em) {
        this.propertyRepository = propertyRepository;
        this.em = em;
    }

    @Transactional(readOnly = true)
    public ResultPageDTO<PropertyPublicResponse> list(int page, int size) {
        if (page < 0 || size < 1 || size > 50) {
            throw new InvalidRequestException("page phải >= 0; size từ 1 đến 50");
        }
        var pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id"));
        var result = propertyRepository.findAllByStatusAndPartner_Status(
                Property.PropertyStatus.ACTIVE, Partner.PartnerStatus.ACTIVE, pageable);
        var content = result.getContent().stream().map(PropertyPublicResponse::fromEntity).toList();
        return ResultPageDTO.of(content, result.getNumber(), result.getSize(), result.getTotalElements());
    }

    @Transactional(readOnly = true)
    public PropertyPublicResponse getById(Long id) {
        if (id == null || id <= 0) {
            throw new InvalidRequestException("id phải là số dương");
        }
        var property = propertyRepository.findByIdAndStatusAndPartner_Status(
                id, Property.PropertyStatus.ACTIVE, Partner.PartnerStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chỗ nghỉ"));
        return PropertyPublicResponse.fromEntity(property);
    }

    @Transactional(readOnly = true)
    public List<PropertyTopResponse> getTopProperties(String city, int limit) {
        int effectiveLimit = Math.min(Math.max(limit, 1), 20);
        String jpql = "SELECT p FROM Property p WHERE p.status = vn.staynest.feature.property.Property.PropertyStatus.ACTIVE " +
                "AND p.partner.status = vn.staynest.feature.partneraccount.Partner.PartnerStatus.ACTIVE " +
                (city != null && !city.isBlank() ? "AND LOWER(p.city) LIKE LOWER(:city) " : "") +
                "ORDER BY p.starRating DESC NULLS LAST, p.id DESC";
        var query = em.createQuery(jpql, Property.class);
        if (city != null && !city.isBlank()) {
            query.setParameter("city", "%" + city.trim() + "%");
        }
        query.setMaxResults(effectiveLimit);
        List<Property> properties = query.getResultList();

        List<PropertyTopResponse> responses = new ArrayList<>();
        for (Property p : properties) {
            BigDecimal minPrice = null;
            try {
                minPrice = em.createQuery(
                        "SELECT MIN(r.basePrice) FROM RoomType r WHERE r.property.id = :propertyId " +
                                "AND r.status = vn.staynest.feature.roomtype.RoomType.RoomStatus.ACTIVE",
                        BigDecimal.class
                ).setParameter("propertyId", p.getId()).getSingleResult();
            } catch (Exception ignored) {}

            BigDecimal avgRating = null;
            Long reviewCount = 0L;
            try {
                Object[] stats = (Object[]) em.createQuery(
                        "SELECT AVG(r.rating), COUNT(r.id) FROM Review r WHERE r.property.id = :propertyId"
                ).setParameter("propertyId", p.getId()).getSingleResult();
                if (stats != null && stats[0] != null) {
                    avgRating = BigDecimal.valueOf((Double) stats[0]).setScale(1, RoundingMode.HALF_UP);
                }
                if (stats != null && stats[1] != null) {
                    reviewCount = (Long) stats[1];
                }
            } catch (Exception ignored) {}

            String highlightReview = null;
            try {
                List<String> comments = em.createQuery(
                        "SELECT r.comment FROM Review r WHERE r.property.id = :propertyId " +
                                "AND r.comment IS NOT NULL AND TRIM(r.comment) <> '' ORDER BY r.id DESC",
                        String.class
                ).setParameter("propertyId", p.getId()).setMaxResults(1).getResultList();
                if (!comments.isEmpty()) {
                    highlightReview = comments.get(0);
                }
            } catch (Exception ignored) {}

            List<String> amenities = p.getAmenities().stream()
                    .map(a -> a.getLabel() != null && !a.getLabel().isBlank() ? a.getLabel() : a.getCode())
                    .toList();

            var gallery = new LinkedHashSet<String>();
            em.createQuery("""
                    SELECT i.asset FROM PropertyImage i WHERE i.property.id = :propertyId
                    ORDER BY i.displayOrder, i.id
                    """, MediaAsset.class).setParameter("propertyId", p.getId())
                    .setMaxResults(9).getResultList().stream().map(MediaAsset::getUrl).forEach(gallery::add);
            em.createQuery("""
                    SELECT i.asset FROM RoomImage i WHERE i.roomType.property.id = :propertyId
                    AND i.roomType.status = vn.staynest.feature.roomtype.RoomType.RoomStatus.ACTIVE
                    ORDER BY i.roomType.id, i.displayOrder, i.id
                    """, MediaAsset.class).setParameter("propertyId", p.getId())
                    .setMaxResults(9).getResultList().stream().map(MediaAsset::getUrl).forEach(gallery::add);
            gallery.remove(p.getPrimaryImageUrl());

            responses.add(new PropertyTopResponse(
                    p.getId(),
                    p.getName(),
                    p.getPropertyType() != null ? p.getPropertyType().name() : "HOTEL",
                    p.getStarRating(),
                    p.getCity(),
                    p.getAddress(),
                    p.getLatitude(),
                    p.getLongitude(),
                    p.getPrimaryImageUrl(),
                    p.isPrimaryImageAi(),
                    avgRating,
                    reviewCount,
                    minPrice != null ? minPrice : BigDecimal.ZERO,
                    "VND",
                    amenities,
                    highlightReview,
                    gallery.stream().limit(8).toList()
            ));
        }

        return responses;
    }
}
