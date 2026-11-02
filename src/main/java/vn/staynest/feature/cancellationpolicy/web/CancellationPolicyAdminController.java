package vn.staynest.feature.cancellationpolicy.web;

import vn.staynest.feature.cancellationpolicy.*;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.staynest.dto.ApiResponse;
import vn.staynest.dto.ResultPageDTO;
import vn.staynest.feature.cancellationpolicy.dto.CancellationPolicyResponse;

@RestController
@RequestMapping("/api/v1/admin/cancellation-policies")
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
}
