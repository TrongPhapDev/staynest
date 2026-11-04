package vn.staynest.feature.property.web;

import vn.staynest.feature.property.*;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import vn.staynest.dto.ApiResponse;
import vn.staynest.dto.ResultPageDTO;
import vn.staynest.feature.property.dto.CreatePropertyRequest;
import vn.staynest.feature.property.dto.PropertyResponse;

@RestController
@RequestMapping("/api/v1/properties")
public class PropertyController {
    private final PropertyService propertyService;

    public PropertyController(PropertyService propertyService) {
        this.propertyService = propertyService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<PropertyResponse>> create(
            @Valid @RequestBody CreatePropertyRequest request) {
        PropertyResponse result = propertyService.create(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created("Tạo chỗ nghỉ thành công", result));
    }
    @GetMapping("/mine")
    public ResponseEntity<ApiResponse<ResultPageDTO<PropertyResponse>>> listMine(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size,
            @RequestParam(name = "partnerId", required = false) Long partnerId) {
        var result = propertyService.listMine(page, size, partnerId);
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách chỗ nghỉ của bạn thành công", result));
    }

    @GetMapping("/mine/{id}")
    public ResponseEntity<ApiResponse<PropertyResponse>> getMineById(@PathVariable("id") Long id) {
        PropertyResponse result = propertyService.getMineById(id);
        return ResponseEntity.ok(ApiResponse.success("Lấy chi tiết chỗ nghỉ thành công", result));
    }
}
