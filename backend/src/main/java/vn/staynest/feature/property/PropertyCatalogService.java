package vn.staynest.feature.property;

import jakarta.persistence.EntityManager;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.staynest.dto.ResultPageDTO;
import vn.staynest.exception.InvalidRequestException;
import vn.staynest.exception.ResourceNotFoundException;
import vn.staynest.feature.partneraccount.Partner;
import vn.staynest.feature.property.dto.PropertyPublicResponse;
import vn.staynest.feature.property.dto.PropertyTopResponse;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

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
    @SuppressWarnings("unchecked")
    public List<PropertyTopResponse> getTopProperties(String city, int limit) {
        int effectiveLimit = Math.min(Math.max(limit, 1), 20);
        boolean hasCity = city != null && !city.isBlank();
        String jpql = "SELECT p FROM Property p WHERE p.status = vn.staynest.feature.property.Property.PropertyStatus.ACTIVE " +
                "AND p.partner.status = vn.staynest.feature.partneraccount.Partner.PartnerStatus.ACTIVE " +
                (hasCity ? "AND p.city = :city " : "") +
                "ORDER BY p.starRating DESC NULLS LAST, p.id DESC";
        var query = em.createQuery(jpql, Property.class);
        if (hasCity) {
            query.setParameter("city", city.trim());
        }
        query.setMaxResults(effectiveLimit);
        List<Property> properties = query.getResultList();
        if (properties.isEmpty()) {
            return List.of();
        }

        List<Long> propertyIds = properties.stream().map(Property::getId).toList();

        // 1. Batch MIN(basePrice) per property
        Map<Long, BigDecimal> minPrices = new HashMap<>();
        List<Object[]> priceRows = em.createQuery(
                "SELECT r.property.id, MIN(r.basePrice) FROM RoomType r " +
                        "WHERE r.property.id IN :ids AND r.status = vn.staynest.feature.roomtype.RoomType.RoomStatus.ACTIVE " +
                        "GROUP BY r.property.id",
                Object[].class
        ).setParameter("ids", propertyIds).getResultList();
        for (Object[] row : priceRows) {
            minPrices.put((Long) row[0], (BigDecimal) row[1]);
        }

        // 2. Batch AVG(rating) & COUNT(id) per property
        Map<Long, BigDecimal> avgRatings = new HashMap<>();
        Map<Long, Long> reviewCounts = new HashMap<>();
        List<Object[]> statRows = em.createQuery(
                "SELECT r.property.id, AVG(r.rating), COUNT(r.id) FROM Review r " +
                        "WHERE r.property.id IN :ids GROUP BY r.property.id",
                Object[].class
        ).setParameter("ids", propertyIds).getResultList();
        for (Object[] row : statRows) {
            Long pid = (Long) row[0];
            if (row[1] != null) {
                avgRatings.put(pid, BigDecimal.valueOf(((Number) row[1]).doubleValue()).setScale(1, RoundingMode.HALF_UP));
            }
            if (row[2] != null) {
                reviewCounts.put(pid, ((Number) row[2]).longValue());
            }
        }

        // 3. Batch latest 1 non-empty review comment per property using MySQL 8 ROW_NUMBER()
        Map<Long, String> highlightReviews = new HashMap<>();
        List<Object[]> highlightRows = em.createNativeQuery(
                "SELECT property_id, comment FROM (" +
                        "SELECT property_id, comment, ROW_NUMBER() OVER (PARTITION BY property_id ORDER BY id DESC) AS rn " +
                        "FROM reviews WHERE property_id IN (:ids) AND comment IS NOT NULL AND TRIM(comment) <> ''" +
                        ") t WHERE rn = 1"
        ).setParameter("ids", propertyIds).getResultList();
        for (Object[] row : highlightRows) {
            highlightReviews.put(((Number) row[0]).longValue(), (String) row[1]);
        }

        // 4. Batch amenities per property (avoids lazy @ManyToMany N+1)
        Map<Long, List<String>> amenitiesByProp = new HashMap<>();
        List<Object[]> amenityRows = em.createQuery(
                "SELECT p.id, a.code, a.label FROM Property p JOIN p.amenities a WHERE p.id IN :ids",
                Object[].class
        ).setParameter("ids", propertyIds).getResultList();
        for (Object[] row : amenityRows) {
            Long pid = (Long) row[0];
            String code = (String) row[1];
            String label = (String) row[2];
            amenitiesByProp.computeIfAbsent(pid, k -> new ArrayList<>())
                    .add(label != null && !label.isBlank() ? label : code);
        }

        // 5. Batch property gallery images
        Map<Long, Set<String>> galleriesByProp = new HashMap<>();
        List<Object[]> propImgRows = em.createQuery(
                "SELECT i.property.id, i.asset.id FROM PropertyImage i " +
                        "WHERE i.property.id IN :ids ORDER BY i.property.id, i.displayOrder, i.id",
                Object[].class
        ).setParameter("ids", propertyIds).getResultList();
        for (Object[] row : propImgRows) {
            Long pid = (Long) row[0];
            Set<String> set = galleriesByProp.computeIfAbsent(pid, k -> new LinkedHashSet<>());
            if (set.size() < 9) {
                set.add("/api/v1/media/" + row[1]);
            }
        }

        // 6. Batch active room gallery images
        List<Object[]> roomImgRows = em.createQuery(
                "SELECT i.roomType.property.id, i.asset.id FROM RoomImage i " +
                        "WHERE i.roomType.property.id IN :ids " +
                        "AND i.roomType.status = vn.staynest.feature.roomtype.RoomType.RoomStatus.ACTIVE " +
                        "ORDER BY i.roomType.property.id, i.roomType.id, i.displayOrder, i.id",
                Object[].class
        ).setParameter("ids", propertyIds).getResultList();
        for (Object[] row : roomImgRows) {
            Long pid = (Long) row[0];
            Set<String> set = galleriesByProp.computeIfAbsent(pid, k -> new LinkedHashSet<>());
            if (set.size() < 12) {
                set.add("/api/v1/media/" + row[1]);
            }
        }

        List<PropertyTopResponse> responses = new ArrayList<>(properties.size());
        for (Property p : properties) {
            Long pid = p.getId();
            Set<String> gallery = galleriesByProp.getOrDefault(pid, new LinkedHashSet<>());
            gallery.remove(p.getPrimaryImageUrl());

            responses.add(new PropertyTopResponse(
                    pid,
                    p.getName(),
                    p.getPropertyType() != null ? p.getPropertyType().name() : "HOTEL",
                    p.getStarRating(),
                    p.getCity(),
                    p.getAddress(),
                    p.getLatitude(),
                    p.getLongitude(),
                    p.getPrimaryImageUrl(),
                    p.isPrimaryImageAi(),
                    avgRatings.get(pid),
                    reviewCounts.getOrDefault(pid, 0L),
                    minPrices.getOrDefault(pid, BigDecimal.ZERO),
                    "VND",
                    amenitiesByProp.getOrDefault(pid, List.of()),
                    highlightReviews.get(pid),
                    gallery.stream().limit(8).toList()
            ));
        }

        return responses;
    }
}
