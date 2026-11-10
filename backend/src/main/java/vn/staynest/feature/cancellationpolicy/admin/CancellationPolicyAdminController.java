package vn.staynest.feature.cancellationpolicy.admin;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.staynest.dto.ApiResponse;
import vn.staynest.dto.ResultPageDTO;
import vn.staynest.feature.cancellationpolicy.CancellationPolicy;
import vn.staynest.feature.cancellationpolicy.CancellationPolicyService;
import vn.staynest.feature.cancellationpolicy.dto.CancellationPolicyResponse;
import vn.staynest.feature.cancellationpolicy.dto.CreateCancellationPolicyRequest;
import vn.staynest.feature.cancellationpolicy.dto.UpdateCancellationPolicyRequest;
import vn.staynest.security.ApiPaths;

@RestController
@RequestMapping(ApiPaths.ADMIN + "/cancellation-policies")
public class CancellationPolicyAdminController {
    private final CancellationPolicyService service;

    public CancellationPolicyAdminController(CancellationPolicyService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<ResultPageDTO<CancellationPolicyResponse>>> list(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size,
            @RequestParam(name = "status", required = false) CancellationPolicy.PolicyStatus status) {
        return ResponseEntity
                .ok(ApiResponse.success("Lấy danh sách chính sách hủy thành công", service.list(page, size, status)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<CancellationPolicyResponse>> create(
            @Valid @RequestBody CreateCancellationPolicyRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created("Tạo chính sách hủy thành công", service.create(request)));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ApiResponse<CancellationPolicyResponse>> update(@PathVariable("id") Long id,
            @Valid @RequestBody UpdateCancellationPolicyRequest request) {
        return ResponseEntity
                .ok(ApiResponse.success("Cập nhật chính sách hủy thành công", service.update(id, request)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable("id") Long id) {
        service.delete(id);
        return ResponseEntity.ok(ApiResponse.success("Xóa chính sách hủy thành công", null));
    }
}
