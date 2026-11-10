package vn.staynest.feature.property.dto;

import java.math.BigDecimal;
import vn.staynest.feature.property.Property;

public record PropertyPublicResponse(
        Long id,
        String name,
        String propertyType,
        Byte starRating,
        String city,
        String address,
        BigDecimal latitude,
        BigDecimal longitude,
        String description, String primaryImageUrl, boolean primaryImageAi) {
    public PropertyPublicResponse(Long id, String name, String propertyType, Byte starRating, String city,
            String address, BigDecimal latitude, BigDecimal longitude, String description) {
        this(id, name, propertyType, starRating, city, address, latitude, longitude, description, null, false);
    }
    public static PropertyPublicResponse fromEntity(Property property) {
        return new PropertyPublicResponse(property.getId(), property.getName(), property.getPropertyType().name(),
                property.getStarRating(), property.getCity(), property.getAddress(), property.getLatitude(),
                property.getLongitude(), property.getDescription(), property.getPrimaryImageUrl(), property.isPrimaryImageAi());
    }
}
