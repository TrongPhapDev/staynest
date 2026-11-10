package vn.staynest.feature.stats;

import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.staynest.dto.ApiResponse;
import vn.staynest.security.ApiPaths;

@RestController
@RequestMapping(ApiPaths.PARTNER + "/properties/{propertyId:[0-9]+}/performance")
@PreAuthorize("hasRole('PARTNER')")
public class PartnerPerformanceController {
    private final PartnerPerformance performance;

    public PartnerPerformanceController(PartnerPerformance performance) {
        this.performance = performance;
    }

    @GetMapping
    public ApiResponse<PartnerPerformance.Report> report(
            @PathVariable("propertyId") long propertyId,
            @RequestParam("from") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam("to") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ApiResponse.success("Tải báo cáo chỗ nghỉ thành công", performance.report(propertyId, from, to));
    }
}
