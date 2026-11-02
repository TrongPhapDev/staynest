package vn.staynest.feature.search;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.staynest.dto.ResultPageDTO;
import vn.staynest.exception.InvalidRequestException;
import vn.staynest.feature.search.dto.*;

@Service
public class PropertySearchServiceImpl implements PropertySearchService {
    private final SearchRequestValidator validator;
    private final PropertySearchRepository repository;

    public PropertySearchServiceImpl(SearchRequestValidator validator, PropertySearchRepository repository) {
        this.validator = validator;
        this.repository = repository;
    }

                                                                                   
                          
    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ResultPageDTO<PropertySearchResponse> search(PropertySearchRequest request) {
        var criteria = validator.validate(request);
        if (criteria.sort() != SearchCriteria.Sort.TOTAL_PRICE_ASC) {
            throw new InvalidRequestException("Sắp xếp theo đánh giá chưa khả dụng; hãy dùng totalPrice,asc");
        }
        if ((long) criteria.page() * criteria.size() > Integer.MAX_VALUE) {
            throw new InvalidRequestException("Trang yêu cầu vượt giới hạn phân trang");
        }
        return repository.search(criteria);
    }
}
