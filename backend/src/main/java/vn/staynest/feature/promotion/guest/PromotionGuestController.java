package vn.staynest.feature.promotion.guest;

import jakarta.validation.Valid;

import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import vn.staynest.dto.*;
import vn.staynest.feature.promotion.dto.*;

import vn.staynest.feature.promotion.*;
import vn.staynest.security.ApiPaths;

@RestController
@RequestMapping(ApiPaths.GUEST + "/promotions")
public class PromotionGuestController {
    private final PromotionService service;

    public PromotionGuestController(PromotionService service) {
        this.service = service;
    }

    @PostMapping("/quote")
    public ApiResponse<PromotionService.Quote> quote(@Valid @RequestBody PromotionQuoteRequest r) {
        return ApiResponse.success(
                "Giá tham khảo; giá cuối được chốt khi đặt phòng", service.quote(r));
    }
}
