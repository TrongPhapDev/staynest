package vn.staynest.feature.review.guest;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.*;

import vn.staynest.dto.ApiResponse;

import vn.staynest.feature.review.*;
import vn.staynest.security.ApiPaths;

@RestController
@RequestMapping(ApiPaths.GUEST + "/reviews")
public class ReviewGuestController {
    private final ReviewService service;

    public ReviewGuestController(ReviewService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(org.springframework.http.HttpStatus.CREATED)
    public ApiResponse<?> create(@Valid @RequestBody ReviewService.Create input) {
        return ApiResponse.created("Đã gửi đánh giá", service.create(input));
    }

    @GetMapping("/eligible")
    public ApiResponse<?> eligible(@RequestParam Long propertyId) {
        return ApiResponse.success("Lượt lưu trú có thể đánh giá", service.eligible(propertyId));
    }
}
