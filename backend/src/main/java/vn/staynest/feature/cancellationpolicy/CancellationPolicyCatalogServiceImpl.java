package vn.staynest.feature.cancellationpolicy;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.staynest.dto.ResultPageDTO;
import vn.staynest.exception.*;
import vn.staynest.feature.cancellationpolicy.dto.CancellationPolicyPublicResponse;

@Service
@Transactional(readOnly = true)
public class CancellationPolicyCatalogServiceImpl implements CancellationPolicyCatalogService {
    private final CancellationPolicyRepository policies;

    public CancellationPolicyCatalogServiceImpl(CancellationPolicyRepository policies) {
        this.policies = policies;
    }

    @Override
    public ResultPageDTO<CancellationPolicyPublicResponse> list(int page, int size) {
        if (page < 0 || size < 1 || size > 50) {
            throw new InvalidRequestException("page >= 0; size từ 1 đến 50");
        }
        var result = policies.findAllByStatus(CancellationPolicy.PolicyStatus.ACTIVE,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id")));
        return ResultPageDTO.of(result.getContent().stream().map(CancellationPolicyPublicResponse::fromEntity).toList(),
                result.getNumber(), result.getSize(), result.getTotalElements());
    }

    @Override
    public CancellationPolicyPublicResponse getById(Long id) {
        if (id == null || id <= 0) {
            throw new InvalidRequestException("id phải là số dương");
        }
        return policies.findByIdAndStatus(id, CancellationPolicy.PolicyStatus.ACTIVE)
                .map(CancellationPolicyPublicResponse::fromEntity)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chính sách hủy"));
    }
}
