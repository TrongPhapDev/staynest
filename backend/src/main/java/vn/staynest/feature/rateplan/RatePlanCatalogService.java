package vn.staynest.feature.rateplan;

import vn.staynest.dto.ResultPageDTO;
import vn.staynest.feature.rateplan.dto.RatePlanPublicResponse;

public interface RatePlanCatalogService {
    ResultPageDTO<RatePlanPublicResponse> list(Long roomTypeId, int page, int size);

    RatePlanPublicResponse getById(Long id);
}
