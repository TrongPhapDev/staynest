package vn.staynest.feature.availability.partner;

import vn.staynest.feature.availability.*;

import java.time.LocalDate;
import java.util.List;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.staynest.dto.ApiResponse;
import vn.staynest.feature.availability.dto.*;

import vn.staynest.security.ApiPaths;

@RestController
@RequestMapping({ApiPaths.PARTNER + "/availability", ApiPaths.ADMIN + "/availability"})
public class AvailabilityPartnerController {
    private final AvailabilityService service;

    public AvailabilityPartnerController(AvailabilityService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<AvailabilityResponse>> upsert(
            @Valid @RequestBody UpsertAvailabilityRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Cập nhật tồn kho thành công", service.upsert(request)));
    }

    @PutMapping("/bulk")
    public ResponseEntity<ApiResponse<List<AvailabilityResponse>>> bulk(
            @Valid @RequestBody BulkAvailabilityRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Cập nhật lịch tồn kho thành công", service.bulk(request)));
    }

    @GetMapping("/mine")
    public ResponseEntity<ApiResponse<List<AvailabilityResponse>>> listMine(
            @RequestParam("roomTypeId") Long roomTypeId,
            @RequestParam("from") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam("to") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity
                .ok(ApiResponse.success("Lấy lịch tồn kho thành công", service.listMine(roomTypeId, from, to)));
    }
}
