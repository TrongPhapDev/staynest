package vn.staynest.feature.availability.catalog;

import vn.staynest.feature.availability.*;

import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.staynest.dto.ApiResponse;
import vn.staynest.feature.availability.dto.AvailabilityPublicResponse;

import vn.staynest.security.ApiPaths;

@RestController
@RequestMapping(ApiPaths.PUBLIC + "/availability")
public class AvailabilityPublicController {
    private final AvailabilityCatalogService service;

    public AvailabilityPublicController(AvailabilityCatalogService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<AvailabilityPublicResponse>>> list(
            @RequestParam("roomTypeId") Long roomTypeId,
            @RequestParam("from") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam("to") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(ApiResponse.success("Lấy lịch phòng thành công", service.list(roomTypeId, from, to)));
    }
}
