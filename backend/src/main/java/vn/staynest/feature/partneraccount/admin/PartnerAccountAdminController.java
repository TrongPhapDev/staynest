package vn.staynest.feature.partneraccount.admin;

import vn.staynest.feature.partneraccount.*;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.staynest.dto.ApiResponse;
import vn.staynest.security.ApiPaths;
import vn.staynest.dto.ResultPageDTO;
import vn.staynest.feature.partneraccount.dto.CreatePartnerRequest;
import vn.staynest.feature.partneraccount.dto.PartnerResponse;
import vn.staynest.feature.partneraccount.dto.UpdatePartnerRequest;

@RestController
@RequestMapping(ApiPaths.ADMIN + "/partners")
public class PartnerAccountAdminController {
    private final PartnerService partnerService;

    public PartnerAccountAdminController(PartnerService partnerService) {
        this.partnerService = partnerService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<PartnerResponse>> create(
            @Valid @RequestBody CreatePartnerRequest request) {
        PartnerResponse result = partnerService.create(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created("Tạo hồ sơ Partner thành công", result));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<PartnerResponse>> getById(
            @PathVariable("id") Long id) {
        PartnerResponse result = partnerService.getById(id);
        return ResponseEntity.ok(ApiResponse.success(
                "Lấy thông tin Partner thành công", result));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ApiResponse<PartnerResponse>> update(
            @PathVariable("id") Long id,
            @Valid @RequestBody UpdatePartnerRequest request) {
        PartnerResponse result = partnerService.update(id, request);
        return ResponseEntity.ok(ApiResponse.success(
                "Cập nhật Partner thành công", result));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<ResultPageDTO<PartnerResponse>>> list(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size,
            @RequestParam(name = "sort", defaultValue = "id,asc") String sort,
            @RequestParam(name = "status", required = false) Partner.PartnerStatus status) {
        var result = partnerService.list(page, size, sort, status);
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách Partner thành công", result));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable("id") Long id) {
        partnerService.delete(id);
        return ResponseEntity.ok(ApiResponse.success("Xóa hồ sơ Partner thành công", null));
    }
}
