package vn.staynest.feature.rateplan.dto;

import java.math.BigDecimal;
import vn.staynest.feature.cancellationpolicy.dto.CancellationPolicyPublicResponse;
import vn.staynest.feature.rateplan.RatePlan;
import vn.staynest.feature.rateplan.RatePriceCalculator;

public record RatePlanPublicResponse(Long id, Long roomTypeId, String name, boolean isRefundable,
        BigDecimal priceModifierPercent, BigDecimal referenceNightlyPrice, String currency,
        CancellationPolicyPublicResponse cancellationPolicy) {
    public static RatePlanPublicResponse fromEntity(RatePlan plan) {
        return new RatePlanPublicResponse(plan.getId(), plan.getRoomType().getId(), plan.getName(), plan.isRefundable(),
                plan.getPriceModifierPercent(),
                RatePriceCalculator.calculateNightly(plan.getRoomType().getBasePrice(), plan.getPriceModifierPercent()),
                "VND", CancellationPolicyPublicResponse.fromEntity(plan.getCancellationPolicy()));
    }
}
