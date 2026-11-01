package vn.staynest.feature.cancellationpolicy;

import vn.staynest.dto.ResultPageDTO;
import vn.staynest.feature.cancellationpolicy.dto.CancellationPolicyPublicResponse;

public interface CancellationPolicyCatalogService {
    ResultPageDTO<CancellationPolicyPublicResponse> list(int page, int size);

    CancellationPolicyPublicResponse getById(Long id);
}
