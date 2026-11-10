package vn.staynest.feature.roomtype.catalog;

import vn.staynest.feature.roomtype.*;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.staynest.dto.ApiResponse;
import vn.staynest.dto.ResultPageDTO;
import vn.staynest.feature.roomtype.dto.RoomTypePublicResponse;

import vn.staynest.security.ApiPaths;

@RestController
@RequestMapping(ApiPaths.PUBLIC + "/room-types")
public class RoomTypePublicController {
    private final RoomTypeCatalogService service;

    public RoomTypePublicController(RoomTypeCatalogService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<ResultPageDTO<RoomTypePublicResponse>>> list(
            @RequestParam("propertyId") Long propertyId,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size) {
        return ResponseEntity
                .ok(ApiResponse.success("Lấy danh sách loại phòng thành công", service.list(propertyId, page, size)));
    }

    @GetMapping("/{id:[0-9]+}")
    public ResponseEntity<ApiResponse<RoomTypePublicResponse>> getById(@PathVariable("id") Long id) {
        return ResponseEntity.ok(ApiResponse.success("Lấy chi tiết loại phòng thành công", service.getById(id)));
    }
}
