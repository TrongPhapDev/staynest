package vn.staynest.feature.property;

import vn.staynest.dto.ResultPageDTO;
import vn.staynest.feature.property.dto.CreatePropertyRequest;
import vn.staynest.feature.property.dto.PropertyResponse;

public interface PropertyService {
    PropertyResponse create(CreatePropertyRequest request);

    ResultPageDTO<PropertyResponse> listMine(int page, int size, Long partnerId);

    PropertyResponse getMineById(Long id);
}
