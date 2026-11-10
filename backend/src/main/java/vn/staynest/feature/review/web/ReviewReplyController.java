package vn.staynest.feature.review.web;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.*;

import vn.staynest.dto.ApiResponse;

import vn.staynest.feature.review.ReviewService;
import vn.staynest.security.ApiPaths;

@RestController
@RequestMapping({ApiPaths.PARTNER + "/reviews", ApiPaths.ADMIN + "/reviews"})
public class ReviewReplyController {
    private final ReviewService service;

    public ReviewReplyController(ReviewService service) {
        this.service = service;
    }

    @GetMapping("/property/{id}")
    public ApiResponse<ReviewService.Summary> list(
            @PathVariable Long id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "5") int size,
            @RequestParam(required = false) Integer rating,
            @RequestParam(defaultValue = "NEWEST") String sort) {
        return ApiResponse.success("Đánh giá từ khách lưu trú", service.listManaged(id, page, size, rating, sort));
    }

    @PatchMapping("/{id}/response")
    public ApiResponse<?> reply(
            @PathVariable Long id, @Valid @RequestBody ReviewService.Reply input) {
        return ApiResponse.success("Đã lưu phản hồi", service.reply(id, input));
    }
}
