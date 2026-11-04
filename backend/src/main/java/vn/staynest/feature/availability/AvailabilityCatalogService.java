package vn.staynest.feature.availability;

import java.time.LocalDate;
import java.util.List;
import vn.staynest.feature.availability.dto.AvailabilityPublicResponse;

public interface AvailabilityCatalogService {
    List<AvailabilityPublicResponse> list(Long roomTypeId, LocalDate from, LocalDate to);
}
