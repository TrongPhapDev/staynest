package vn.staynest.feature.property.dto;

import java.math.BigDecimal;
import java.time.Instant;

import vn.staynest.feature.property.Property;

public record PropertyResponse(
        Long id,
        Long partnerId,
        String name,
        String propertyType,
        Byte starRating,
        String city,
        String address,
        BigDecimal latitude,
        BigDecimal longitude,
        String description,
        String status,
        Instant createdAt,
        Instant updatedAt) {
    public static PropertyResponse fromEntity(Property property) {
        return new PropertyResponse(
                property.getId(),
                property.getPartner().getId(),
                property.getName(),
                property.getPropertyType().name(),
                property.getStarRating(),
                property.getCity(),
                property.getAddress(),
                property.getLatitude(),
                property.getLongitude(),
                property.getDescription(),
                property.getStatus().name(),
                property.getCreatedAt(),
                property.getUpdatedAt());
    }
}
