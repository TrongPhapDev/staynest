package vn.staynest.feature.roomtype;

import vn.staynest.dto.ResultPageDTO;
import vn.staynest.feature.roomtype.dto.CreateRoomTypeRequest;
import vn.staynest.feature.roomtype.dto.RoomTypeResponse;
import vn.staynest.feature.roomtype.dto.UpdateRoomTypeRequest;

public interface RoomTypeService {
    RoomTypeResponse create(CreateRoomTypeRequest request);

    ResultPageDTO<RoomTypeResponse> listMine(Long propertyId, int page, int size);

    RoomTypeResponse update(Long id, UpdateRoomTypeRequest request);

    void delete(Long id);
}
