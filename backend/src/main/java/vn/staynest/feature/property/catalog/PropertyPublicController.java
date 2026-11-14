package vn.staynest.feature.property.catalog;

import vn.staynest.feature.property.*;
import vn.staynest.security.ApiPaths;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.staynest.dto.ApiResponse;
import vn.staynest.dto.ResultPageDTO;
import vn.staynest.feature.property.dto.PropertyPublicResponse;
import vn.staynest.feature.property.dto.PropertyTopResponse;

import java.util.List;

@RestController
@RequestMapping(ApiPaths.PUBLIC + "/properties")
public class PropertyPublicController {
    private final PropertyCatalogService propertyCatalogService;

    public PropertyPublicController(PropertyCatalogService propertyCatalogService) {
        this.propertyCatalogService = propertyCatalogService;
    }

    @GetMapping("/top")
    public ResponseEntity<ApiResponse<List<PropertyTopResponse>>> getTop(
            @RequestParam(name = "city", required = false) String city,
            @RequestParam(name = "limit", defaultValue = "10") int limit) {
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách chỗ nghỉ hàng đầu thành công",
                propertyCatalogService.getTopProperties(city, limit)));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<ResultPageDTO<PropertyPublicResponse>>> list(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách chỗ nghỉ thành công",
                propertyCatalogService.list(page, size)));
    }

    @GetMapping("/{id:[0-9]+}")
    public ResponseEntity<ApiResponse<PropertyPublicResponse>> getById(@PathVariable("id") Long id) {
        return ResponseEntity.ok(ApiResponse.success("Lấy chi tiết chỗ nghỉ thành công",
                propertyCatalogService.getById(id)));
    }
}
