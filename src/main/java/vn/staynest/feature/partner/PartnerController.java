package vn.staynest.feature.partner;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.staynest.dto.ApiResponse;
import vn.staynest.feature.partner.dto.CreatePartnerRequest;
import vn.staynest.feature.partner.dto.PartnerResponse;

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
}
