package vn.staynest.feature.search;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import vn.staynest.dto.ResultPageDTO;
import vn.staynest.exception.InvalidRequestException;
import vn.staynest.feature.search.dto.*;

@Service
public class PropertySearchService {
    private final SearchRequestValidator validator;
    private final CriteriaPropertySearchRepository repository;

    public PropertySearchService(
            SearchRequestValidator validator, CriteriaPropertySearchRepository repository) {
        this.validator = validator;
        this.repository = repository;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ResultPageDTO<PropertySearchResponse> search(PropertySearchRequest request) {
        var criteria = validator.validate(request);
        if ((long) criteria.page() * criteria.size() > Integer.MAX_VALUE) {
            throw new InvalidRequestException("Trang yêu cầu vượt giới hạn phân trang");
        }
        return repository.search(criteria);
    }
}
