package vn.staynest.feature.roomtype.partner;

import vn.staynest.feature.roomtype.*;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.staynest.dto.ApiResponse;
import vn.staynest.dto.ResultPageDTO;
import vn.staynest.feature.roomtype.dto.CreateRoomTypeRequest;
import vn.staynest.feature.roomtype.dto.RoomTypeResponse;
import vn.staynest.feature.roomtype.dto.UpdateRoomTypeRequest;

import vn.staynest.security.ApiPaths;

@RestController
@RequestMapping({ApiPaths.PARTNER + "/room-types", ApiPaths.ADMIN + "/room-types"})
public class RoomTypePartnerController {
    private final RoomTypeService service;

    public RoomTypePartnerController(RoomTypeService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<RoomTypeResponse>> create(@Valid @RequestBody CreateRoomTypeRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created("Tạo loại phòng thành công", service.create(request)));
    }

    @GetMapping("/mine")
    public ResponseEntity<ApiResponse<ResultPageDTO<RoomTypeResponse>>> listMine(
            @RequestParam("propertyId") Long propertyId,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size) {
        return ResponseEntity.ok(
                ApiResponse.success("Lấy danh sách loại phòng thành công", service.listMine(propertyId, page, size)));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ApiResponse<RoomTypeResponse>> update(@PathVariable("id") Long id,
            @Valid @RequestBody UpdateRoomTypeRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Cập nhật loại phòng thành công", service.update(id, request)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable("id") Long id) {
        service.delete(id);
        return ResponseEntity.ok(ApiResponse.success("Xóa loại phòng thành công", null));
    }
}
