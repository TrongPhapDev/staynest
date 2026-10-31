package vn.staynest.feature.property;

import vn.staynest.dto.ResultPageDTO;
import vn.staynest.feature.property.dto.PropertyPublicResponse;

public interface PropertyCatalogService {
    ResultPageDTO<PropertyPublicResponse> list(int page, int size);

    PropertyPublicResponse getById(Long id);
}
