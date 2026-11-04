package vn.staynest.feature.cancellationpolicy.dto;

import java.math.BigDecimal;
import jakarta.validation.constraints.*;
import vn.staynest.feature.cancellationpolicy.CancellationPolicy;

                                                    
public record UpdateCancellationPolicyRequest(
                @NotBlank @Size(max = 150) String name,
                @NotNull @Min(0) Integer freeCancelBeforeHours,
                @NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 2) BigDecimal penaltyPercent,
                @NotNull CancellationPolicy.PolicyStatus status) {
}
