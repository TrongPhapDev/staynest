package vn.staynest.feature.stats.admin;

import vn.staynest.security.ApiPaths;

import vn.staynest.feature.stats.*;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.staynest.dto.ApiResponse;

@RestController
@RequestMapping(ApiPaths.ADMIN + "/stats")
public class StatsAdminController {
    private final AdminStatsService service;

    public StatsAdminController(AdminStatsService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<AdminStatsResponse>> report(@RequestParam String from, @RequestParam String to) {
        return ResponseEntity.ok(ApiResponse.success("Lấy thống kê thành công", service.report(from, to)));
    }
}
