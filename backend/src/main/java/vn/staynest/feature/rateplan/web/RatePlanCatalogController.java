package vn.staynest.feature.rateplan.web;

import vn.staynest.feature.rateplan.*;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.staynest.dto.ApiResponse;
import vn.staynest.dto.ResultPageDTO;
import vn.staynest.feature.rateplan.dto.RatePlanPublicResponse;

@RestController
@RequestMapping("/api/v1/rate-plans")
public class RatePlanCatalogController {
    private final RatePlanCatalogService service;

    public RatePlanCatalogController(RatePlanCatalogService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<ResultPageDTO<RatePlanPublicResponse>>> list(
            @RequestParam("roomTypeId") Long roomTypeId,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size) {
        return ResponseEntity
                .ok(ApiResponse.success("Lấy danh sách gói giá thành công", service.list(roomTypeId, page, size)));
    }

    @GetMapping("/{id:[0-9]+}")
    public ResponseEntity<ApiResponse<RatePlanPublicResponse>> getById(@PathVariable("id") Long id) {
        return ResponseEntity.ok(ApiResponse.success("Lấy gói giá thành công", service.getById(id)));
    }
}
