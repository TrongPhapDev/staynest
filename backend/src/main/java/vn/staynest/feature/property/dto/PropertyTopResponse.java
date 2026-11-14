package vn.staynest.feature.property.dto;

import java.math.BigDecimal;
import java.util.List;

public record PropertyTopResponse(
        Long id,
        String name,
        String propertyType,
        Byte starRating,
        String city,
        String address,
        BigDecimal latitude,
        BigDecimal longitude,
        String primaryImageUrl,
        boolean primaryImageAi,
        BigDecimal reviewRating,
        Long reviewCount,
        BigDecimal minPrice,
        String currency,
        List<String> amenities,
        String highlightReview,
        List<String> galleryImages
) {}

