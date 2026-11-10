package vn.staynest.feature.review.catalog;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.*;

import vn.staynest.dto.ApiResponse;

import vn.staynest.feature.review.*;
import vn.staynest.security.ApiPaths;

@RestController
@RequestMapping(ApiPaths.PUBLIC + "/reviews")
public class ReviewPublicController {
    private final ReviewService service;

    public ReviewPublicController(ReviewService service) {
        this.service = service;
    }

    @GetMapping("/property/{id}")
    public ApiResponse<?> list(
            @PathVariable Long id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "5") int size,
            @RequestParam(required = false) Integer rating,
            @RequestParam(defaultValue = "NEWEST") String sort) {
        return ApiResponse.success(
                "Đánh giá từ khách lưu trú", service.list(id, page, size, rating, sort));
    }
}
