package vn.staynest.feature.property.web;

import vn.staynest.feature.property.*;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.staynest.dto.ApiResponse;
import vn.staynest.feature.property.dto.PropertyResponse;
import vn.staynest.feature.property.dto.UpdatePropertyRequest;

@RestController
@RequestMapping("/api/v1/properties")
public class PropertyLifecycleController {
    private final PropertyLifecycleService service;
    public PropertyLifecycleController(PropertyLifecycleService service) { this.service = service; }

    @PatchMapping("/{id}")
    public ResponseEntity<ApiResponse<PropertyResponse>> update(@PathVariable("id") Long id,
            @Valid @RequestBody UpdatePropertyRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Cập nhật chỗ nghỉ thành công", service.update(id, request)));
    }

    @PostMapping("/{id}/submit")
    public ResponseEntity<ApiResponse<PropertyResponse>> submit(@PathVariable("id") Long id) {
        return ResponseEntity.ok(ApiResponse.success("Gửi duyệt chỗ nghỉ thành công", service.submit(id)));
    }

    @PostMapping("/{id}/deactivate")
    public ResponseEntity<ApiResponse<PropertyResponse>> deactivate(@PathVariable("id") Long id) {
        return ResponseEntity.ok(ApiResponse.success("Ngừng hiển thị chỗ nghỉ thành công", service.deactivate(id)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable("id") Long id) {
        service.delete(id);
        return ResponseEntity.ok(ApiResponse.success("Xóa bản nháp thành công", null));
    }
}
