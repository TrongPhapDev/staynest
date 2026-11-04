package vn.staynest.feature.cancellationpolicy.web;

import vn.staynest.feature.cancellationpolicy.*;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.staynest.dto.ApiResponse;
import vn.staynest.dto.ResultPageDTO;
import vn.staynest.feature.cancellationpolicy.dto.CancellationPolicyPublicResponse;

@RestController
@RequestMapping("/api/v1/cancellation-policies")
public class CancellationPolicyCatalogController {
    private final CancellationPolicyCatalogService service;

    public CancellationPolicyCatalogController(CancellationPolicyCatalogService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<ResultPageDTO<CancellationPolicyPublicResponse>>> list(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size) {
        return ResponseEntity
                .ok(ApiResponse.success("Lấy danh sách chính sách hủy thành công", service.list(page, size)));
    }

    @GetMapping("/{id:[0-9]+}")
    public ResponseEntity<ApiResponse<CancellationPolicyPublicResponse>> getById(@PathVariable("id") Long id) {
        return ResponseEntity.ok(ApiResponse.success("Lấy chính sách hủy thành công", service.getById(id)));
    }
}
