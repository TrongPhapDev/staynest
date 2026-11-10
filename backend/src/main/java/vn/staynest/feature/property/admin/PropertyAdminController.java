package vn.staynest.feature.property.admin;

import vn.staynest.feature.property.*;
import vn.staynest.security.ApiPaths;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.staynest.dto.ApiResponse;
import vn.staynest.dto.ResultPageDTO;
import vn.staynest.feature.property.dto.PropertyAdminResponse;
import vn.staynest.feature.property.dto.RejectPropertyRequest;

@RestController
@RequestMapping(ApiPaths.ADMIN + "/properties")
public class PropertyAdminController {
    private final PropertyAdminService propertyAdminService;

    public PropertyAdminController(PropertyAdminService propertyAdminService) {
        this.propertyAdminService = propertyAdminService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<ResultPageDTO<PropertyAdminResponse>>> list(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size,
            @RequestParam(name = "status", required = false) Property.PropertyStatus status,
            @RequestParam(name = "partnerId", required = false) Long partnerId) {
        var result = propertyAdminService.list(page, size, status, partnerId);
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách kiểm duyệt thành công", result));
    }

    @PostMapping("/{id}/approve")
    public ResponseEntity<ApiResponse<PropertyAdminResponse>> approve(@PathVariable("id") Long id) {
        return ResponseEntity.ok(ApiResponse.success("Duyệt chỗ nghỉ thành công", propertyAdminService.approve(id)));
    }

    @PostMapping("/{id}/reject")
    public ResponseEntity<ApiResponse<PropertyAdminResponse>> reject(
            @PathVariable("id") Long id, @Valid @RequestBody RejectPropertyRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Từ chối chỗ nghỉ thành công",
                propertyAdminService.reject(id, request)));
    }
}
