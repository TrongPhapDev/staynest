package vn.staynest.feature.search.web;

import vn.staynest.feature.search.*;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.validation.BindingResult;
import jakarta.validation.Valid;
import vn.staynest.dto.ApiResponse;
import vn.staynest.dto.ResultPageDTO;
import vn.staynest.exception.InvalidRequestException;
import vn.staynest.feature.search.dto.*;

@RestController
@RequestMapping("/api/v1/properties/search")
public class PropertySearchController {
    private final PropertySearchService service;

    public PropertySearchController(PropertySearchService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<ResultPageDTO<PropertySearchResponse>>> search(
            @Valid @ModelAttribute PropertySearchRequest request, BindingResult binding) {
        if (binding.hasErrors()) {
            throw new InvalidRequestException("Tham số tìm phòng không hợp lệ");
        }
        return ResponseEntity.ok(ApiResponse.success("Tìm phòng thành công", service.search(request)));
    }
}
