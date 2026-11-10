package vn.staynest.feature.property.partner;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.staynest.dto.ApiResponse;
import vn.staynest.dto.ResultPageDTO;
import vn.staynest.feature.property.PropertyService;
import vn.staynest.feature.property.PropertyLifecycleService;
import vn.staynest.feature.property.dto.*;
import vn.staynest.security.ApiPaths;

@RestController
@RequestMapping({ApiPaths.PARTNER + "/properties", ApiPaths.ADMIN + "/properties"})
public class PropertyPartnerController {
    private final PropertyService service;
    private final PropertyLifecycleService lifecycle;

    public PropertyPartnerController(PropertyService service, PropertyLifecycleService lifecycle) {
        this.service = service;
        this.lifecycle = lifecycle;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<PropertyResponse>> create(
            @Valid @RequestBody CreatePropertyRequest request) {
        PropertyResponse result = service.create(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created("Tạo chỗ nghỉ thành công", result));
    }
    @GetMapping("/mine")
    public ResponseEntity<ApiResponse<ResultPageDTO<PropertyResponse>>> listMine(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size,
            @RequestParam(name = "partnerId", required = false) Long partnerId) {
        var result = service.listMine(page, size, partnerId);
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách chỗ nghỉ của bạn thành công", result));
    }

    @GetMapping("/mine/{id}")
    public ResponseEntity<ApiResponse<PropertyResponse>> getMineById(@PathVariable("id") Long id) {
        PropertyResponse result = service.getMineById(id);
        return ResponseEntity.ok(ApiResponse.success("Lấy chi tiết chỗ nghỉ thành công", result));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ApiResponse<PropertyResponse>> update(@PathVariable("id") Long id,
            @Valid @RequestBody UpdatePropertyRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Cập nhật chỗ nghỉ thành công", lifecycle.update(id, request)));
    }

    @PostMapping("/{id}/submit")
    public ResponseEntity<ApiResponse<PropertyResponse>> submit(@PathVariable("id") Long id) {
        return ResponseEntity.ok(ApiResponse.success("Gửi duyệt chỗ nghỉ thành công", lifecycle.submit(id)));
    }

    @PostMapping("/{id}/deactivate")
    public ResponseEntity<ApiResponse<PropertyResponse>> deactivate(@PathVariable("id") Long id) {
        return ResponseEntity.ok(ApiResponse.success("Ngừng hiển thị chỗ nghỉ thành công", lifecycle.deactivate(id)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable("id") Long id) {
        lifecycle.delete(id);
        return ResponseEntity.ok(ApiResponse.success("Xóa bản nháp thành công", null));
    }
}
