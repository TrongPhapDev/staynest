package vn.staynest.feature.partner;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.staynest.dto.ApiResponse;
import vn.staynest.feature.partner.dto.CreatePartnerRequest;
import vn.staynest.feature.partner.dto.PartnerResponse;
import vn.staynest.feature.partner.dto.UpdatePartnerRequest;

@RestController
@RequestMapping("api/v1/partners")
public class PartnerController {
    private final PartnerService partnerService;

    public PartnerController(PartnerService partnerService) {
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
}
