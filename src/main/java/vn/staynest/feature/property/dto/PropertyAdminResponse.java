package vn.staynest.feature.property.dto;

import vn.staynest.feature.property.Property;

public record PropertyAdminResponse(PropertyResponse property, String moderationNote) {
    public static PropertyAdminResponse fromEntity(Property property) {
        return new PropertyAdminResponse(PropertyResponse.fromEntity(property), property.getModerationNote());
    }
}
