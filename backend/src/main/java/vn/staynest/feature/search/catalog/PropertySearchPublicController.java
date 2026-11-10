package vn.staynest.feature.search.catalog;

import vn.staynest.feature.search.*;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.validation.BindingResult;
import jakarta.validation.Valid;
import vn.staynest.dto.ApiResponse;
import vn.staynest.dto.ResultPageDTO;
import vn.staynest.exception.InvalidRequestException;
import vn.staynest.feature.search.dto.*;

import vn.staynest.security.ApiPaths;

@RestController
@RequestMapping(ApiPaths.PUBLIC + "/properties/search")
public class PropertySearchPublicController {
    private final PropertySearchService service;

    public PropertySearchPublicController(PropertySearchService service) {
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
