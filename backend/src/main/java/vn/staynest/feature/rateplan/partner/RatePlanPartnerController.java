package vn.staynest.feature.rateplan.partner;

import vn.staynest.feature.rateplan.*;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.staynest.dto.ApiResponse;
import vn.staynest.dto.ResultPageDTO;
import vn.staynest.feature.rateplan.dto.*;

import vn.staynest.security.ApiPaths;

@RestController
@RequestMapping({ApiPaths.PARTNER + "/rate-plans", ApiPaths.ADMIN + "/rate-plans"})
public class RatePlanPartnerController {
    private final RatePlanService service;

    public RatePlanPartnerController(RatePlanService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<RatePlanResponse>> create(@Valid @RequestBody CreateRatePlanRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created("Tạo gói giá thành công", service.create(request)));
    }

    @GetMapping("/mine")
    public ResponseEntity<ApiResponse<ResultPageDTO<RatePlanResponse>>> listMine(
            @RequestParam("roomTypeId") Long roomTypeId,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size) {
        return ResponseEntity
                .ok(ApiResponse.success("Lấy danh sách gói giá thành công", service.listMine(roomTypeId, page, size)));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ApiResponse<RatePlanResponse>> update(@PathVariable("id") Long id,
            @Valid @RequestBody UpdateRatePlanRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Cập nhật gói giá thành công", service.update(id, request)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable("id") Long id) {
        service.delete(id);
        return ResponseEntity.ok(ApiResponse.success("Xóa gói giá thành công", null));
    }
}
