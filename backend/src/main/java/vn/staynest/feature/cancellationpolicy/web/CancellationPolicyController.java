package vn.staynest.feature.cancellationpolicy.web;

import vn.staynest.feature.cancellationpolicy.*;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.staynest.dto.ApiResponse;
import vn.staynest.feature.cancellationpolicy.dto.*;

@RestController
@RequestMapping("/api/v1/cancellation-policies")
public class CancellationPolicyController {
    private final CancellationPolicyService service;

    public CancellationPolicyController(CancellationPolicyService service) {
        this.service = service;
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
