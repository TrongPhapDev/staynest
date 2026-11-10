package vn.staynest.feature.partneraccount.dto;

import java.time.Instant;

import vn.staynest.feature.partneraccount.Partner;

public record PartnerResponse(
        Long id,
        Long userId,
        String companyName,
        String status,
        Instant createdAt,
        Instant updatedAt) {

    public static PartnerResponse fromEntity(Partner partner) {
        return new PartnerResponse(
                partner.getId(),
                partner.getUserId(),
                partner.getCompanyName(),
                partner.getStatus().name(),
                partner.getCreatedAt(),
                partner.getUpdatedAt());
    }

}
