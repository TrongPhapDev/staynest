package vn.staynest.feature.property;

import vn.staynest.feature.property.dto.CreatePropertyRequest;
import vn.staynest.feature.property.dto.PropertyResponse;

public interface PropertyService {
    PropertyResponse create(CreatePropertyRequest request);
}
