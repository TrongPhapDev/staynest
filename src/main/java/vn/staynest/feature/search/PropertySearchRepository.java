package vn.staynest.feature.search;

import vn.staynest.dto.ResultPageDTO;
import vn.staynest.feature.search.dto.PropertySearchResponse;

public interface PropertySearchRepository {
    ResultPageDTO<PropertySearchResponse> search(SearchCriteria criteria);
}
