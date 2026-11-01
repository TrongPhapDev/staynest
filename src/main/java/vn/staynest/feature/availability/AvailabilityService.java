package vn.staynest.feature.availability;

import java.time.LocalDate;
import java.util.List;
import vn.staynest.feature.availability.dto.*;

public interface AvailabilityService {
    AvailabilityResponse upsert(UpsertAvailabilityRequest request);

    List<AvailabilityResponse> listMine(Long roomTypeId, LocalDate from, LocalDate to);

    List<AvailabilityResponse> bulk(BulkAvailabilityRequest request);
}
