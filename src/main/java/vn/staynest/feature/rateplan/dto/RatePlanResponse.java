package vn.staynest.feature.rateplan.dto;

import java.math.BigDecimal;
import java.time.Instant;
import vn.staynest.feature.rateplan.RatePlan;

public record RatePlanResponse(Long id, Long roomTypeId, Long cancellationPolicyId, String name,
        boolean isRefundable, BigDecimal priceModifierPercent, String status, Instant createdAt, Instant updatedAt) {
    public static RatePlanResponse fromEntity(RatePlan plan) {
        return new RatePlanResponse(plan.getId(), plan.getRoomType().getId(), plan.getCancellationPolicy().getId(),
                plan.getName(), plan.isRefundable(), plan.getPriceModifierPercent(), plan.getStatus().name(),
                plan.getCreatedAt(), plan.getUpdatedAt());
    }
}
