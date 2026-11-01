package vn.staynest.feature.cancellationpolicy.dto;

import java.math.BigDecimal;
import java.time.Instant;
import vn.staynest.feature.cancellationpolicy.CancellationPolicy;

public record CancellationPolicyResponse(Long id, String name, int freeCancelBeforeHours, BigDecimal penaltyPercent,
        String status, Instant createdAt, Instant updatedAt) {
    public static CancellationPolicyResponse fromEntity(CancellationPolicy policy) {
        return new CancellationPolicyResponse(policy.getId(), policy.getName(), policy.getFreeCancelBeforeHours(),
                policy.getPenaltyPercent(), policy.getStatus().name(), policy.getCreatedAt(), policy.getUpdatedAt());
    }
}
