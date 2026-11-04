package vn.staynest.feature.cancellationpolicy.dto;

import java.math.BigDecimal;
import vn.staynest.feature.cancellationpolicy.CancellationPolicy;

public record CancellationPolicyPublicResponse(Long id, String name, int freeCancelBeforeHours,
        BigDecimal penaltyPercent) {
    public static CancellationPolicyPublicResponse fromEntity(CancellationPolicy policy) {
        return new CancellationPolicyPublicResponse(policy.getId(), policy.getName(), policy.getFreeCancelBeforeHours(),
                policy.getPenaltyPercent());
    }
}
