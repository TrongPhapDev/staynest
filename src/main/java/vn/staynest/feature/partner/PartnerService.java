package vn.staynest.feature.partner;

import vn.staynest.dto.ResultPageDTO;
import vn.staynest.feature.partner.dto.CreatePartnerRequest;
import vn.staynest.feature.partner.dto.PartnerResponse;
import vn.staynest.feature.partner.dto.UpdatePartnerRequest;

public interface PartnerService {
    PartnerResponse create(CreatePartnerRequest request);

    PartnerResponse getById(Long id);

    PartnerResponse update(Long id, UpdatePartnerRequest request);

    ResultPageDTO<PartnerResponse> list(
            int page, int size, String sort, Partner.PartnerStatus status);

    void delete(Long id);
}
