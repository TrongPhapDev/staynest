package vn.staynest.feature.cancellationpolicy;

import vn.staynest.dto.ResultPageDTO;
import vn.staynest.feature.cancellationpolicy.dto.*;

public interface CancellationPolicyService {
    CancellationPolicyResponse create(CreateCancellationPolicyRequest request);

    ResultPageDTO<CancellationPolicyResponse> list(int page, int size, CancellationPolicy.PolicyStatus status);

    CancellationPolicyResponse update(Long id, UpdateCancellationPolicyRequest request);

    void delete(Long id);
}
