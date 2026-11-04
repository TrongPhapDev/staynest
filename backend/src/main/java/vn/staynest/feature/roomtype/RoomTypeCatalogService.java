package vn.staynest.feature.roomtype;

import vn.staynest.dto.ResultPageDTO;
import vn.staynest.feature.roomtype.dto.RoomTypePublicResponse;

public interface RoomTypeCatalogService {
    ResultPageDTO<RoomTypePublicResponse> list(Long propertyId, int page, int size);

    RoomTypePublicResponse getById(Long id);
}
