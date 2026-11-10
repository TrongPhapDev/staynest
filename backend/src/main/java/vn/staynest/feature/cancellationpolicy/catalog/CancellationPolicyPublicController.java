package vn.staynest.feature.cancellationpolicy.catalog;

import vn.staynest.feature.cancellationpolicy.*;
import vn.staynest.security.ApiPaths;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.staynest.dto.ApiResponse;
import vn.staynest.dto.ResultPageDTO;
import vn.staynest.feature.cancellationpolicy.dto.CancellationPolicyPublicResponse;

@RestController
@RequestMapping(ApiPaths.PUBLIC + "/cancellation-policies")
public class CancellationPolicyPublicController {
    private final CancellationPolicyCatalogService service;

    public CancellationPolicyPublicController(CancellationPolicyCatalogService service) {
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
