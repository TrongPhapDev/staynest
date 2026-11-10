package vn.staynest.feature.promotion.admin;

import jakarta.validation.Valid;

import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import vn.staynest.dto.*;
import vn.staynest.feature.promotion.dto.*;

import vn.staynest.feature.promotion.*;
import vn.staynest.security.ApiPaths;

@RestController
@RequestMapping(ApiPaths.ADMIN + "/promotions")
public class PromotionAdminController {
    private final PromotionService service;

    public PromotionAdminController(PromotionService service) {
        this.service = service;
    }

    @GetMapping
    public ApiResponse<ResultPageDTO<PromotionResponse>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.success("Danh sách mã giảm giá", service.list(page, size));
    }

    @GetMapping("/{id}")
    public ApiResponse<PromotionResponse> detail(@PathVariable Long id) {
        return ApiResponse.success("Mã giảm giá", service.detail(id));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<PromotionResponse>> create(
            @Valid @RequestBody PromotionRequest r) {
        return ResponseEntity.status(201)
                .body(ApiResponse.created("Tạo mã giảm giá thành công", service.create(r)));
    }

    @PatchMapping("/{id}")
    public ApiResponse<PromotionResponse> update(
            @PathVariable Long id, @Valid @RequestBody PromotionRequest r) {
        return ApiResponse.success("Cập nhật mã giảm giá", service.update(id, r));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ApiResponse.success("Xóa mã giảm giá", null);
    }
}
