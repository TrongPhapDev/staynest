package vn.staynest.feature.property;

import vn.staynest.feature.property.dto.PropertyResponse;
import vn.staynest.feature.property.dto.UpdatePropertyRequest;

public interface PropertyLifecycleService {
    PropertyResponse update(Long id, UpdatePropertyRequest request);
    PropertyResponse submit(Long id);
    PropertyResponse deactivate(Long id);
    void delete(Long id);
}
