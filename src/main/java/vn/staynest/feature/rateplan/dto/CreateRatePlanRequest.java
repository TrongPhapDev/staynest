package vn.staynest.feature.rateplan.dto;

import java.math.BigDecimal;
import jakarta.validation.constraints.*;
import vn.staynest.feature.rateplan.RatePlan;

public record CreateRatePlanRequest(
        @NotNull @Positive Long roomTypeId,
        @NotNull @Positive Long cancellationPolicyId,
        @NotBlank @Size(max = 150) String name,
        @NotNull Boolean isRefundable,
        @DecimalMin("-100") @DecimalMax("100") @Digits(integer = 3, fraction = 2) BigDecimal priceModifierPercent,
        @NotNull RatePlan.RateStatus status) {
    public CreateRatePlanRequest {
                                                                                    
                
        if (priceModifierPercent == null) {
            priceModifierPercent = BigDecimal.ZERO;
        }
    }
}
