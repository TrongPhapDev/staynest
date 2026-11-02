package vn.staynest.feature.search;

import vn.staynest.dto.ResultPageDTO;
import vn.staynest.feature.search.dto.*;

public interface PropertySearchService {
    ResultPageDTO<PropertySearchResponse> search(PropertySearchRequest request);
}
