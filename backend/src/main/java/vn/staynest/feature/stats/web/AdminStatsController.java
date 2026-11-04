package vn.staynest.feature.stats.web;

import vn.staynest.feature.stats.*;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.staynest.dto.ApiResponse;

@RestController
@RequestMapping("/api/v1/admin/stats")
public class AdminStatsController {
    private final AdminStatsService service;

    public AdminStatsController(AdminStatsService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<AdminStatsResponse>> report(@RequestParam String from, @RequestParam String to) {
        return ResponseEntity.ok(ApiResponse.success("Lấy thống kê thành công", service.report(from, to)));
    }
}
