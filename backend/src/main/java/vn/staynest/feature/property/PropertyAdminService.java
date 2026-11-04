package vn.staynest.feature.property;

import vn.staynest.dto.ResultPageDTO;
import vn.staynest.feature.property.dto.PropertyAdminResponse;
import vn.staynest.feature.property.dto.RejectPropertyRequest;

public interface PropertyAdminService {
    ResultPageDTO<PropertyAdminResponse> list(int page, int size, Property.PropertyStatus status, Long partnerId);

    PropertyAdminResponse approve(Long id);

    PropertyAdminResponse reject(Long id, RejectPropertyRequest request);
}
