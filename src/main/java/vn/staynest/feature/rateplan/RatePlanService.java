package vn.staynest.feature.rateplan;

import vn.staynest.dto.ResultPageDTO;
import vn.staynest.feature.rateplan.dto.*;

public interface RatePlanService {
    RatePlanResponse create(CreateRatePlanRequest request);

    ResultPageDTO<RatePlanResponse> listMine(Long roomTypeId, int page, int size);

    RatePlanResponse update(Long id, UpdateRatePlanRequest request);

    void delete(Long id);
}
