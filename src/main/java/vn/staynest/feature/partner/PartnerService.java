package vn.staynest.feature.partner;

import vn.staynest.feature.partner.dto.CreatePartnerRequest;
import vn.staynest.feature.partner.dto.PartnerResponse;

public interface PartnerService {
    PartnerResponse create(CreatePartnerRequest request);
}
