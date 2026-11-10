package vn.staynest.feature.catalog.partner;

import jakarta.validation.Valid;

import org.springframework.http.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import vn.staynest.dto.ApiResponse;

import java.util.*;

import vn.staynest.feature.catalog.*;
import vn.staynest.security.ApiPaths;

@RestController
@RequestMapping({ApiPaths.PARTNER, ApiPaths.ADMIN})
public class CatalogContentPartnerController {
    private final CatalogContentService content;
    private final MediaUploadService upload;

    public CatalogContentPartnerController(CatalogContentService content, MediaUploadService upload) {
        this.content = content;
        this.upload = upload;
    }

    @GetMapping("/properties/mine/{id}/experience")
    public ApiResponse<?> manage(@PathVariable Long id) {
        return ApiResponse.success("Nội dung cơ sở", content.read(id, true));
    }

    @PutMapping("/properties/{id}/experience")
    public ApiResponse<?> update(
            @PathVariable Long id, @Valid @RequestBody CatalogContentService.ContentInput input) {
        content.update(id, null, input);
        return ApiResponse.success("Đã lưu nội dung", null);
    }

    @PutMapping("/properties/{id}/rooms/{roomId}/experience")
    public ApiResponse<?> updateRoom(
            @PathVariable Long id,
            @PathVariable Long roomId,
            @Valid @RequestBody CatalogContentService.ContentInput input) {
        content.update(id, roomId, input);
        return ApiResponse.success("Đã lưu thông tin phòng", null);
    }

    @PostMapping(value = "/media", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<?> upload(
            @RequestParam MultipartFile file,
            @RequestParam(defaultValue = "false") boolean illustrative)
            throws java.io.IOException {
        return ApiResponse.created("Đã tải ảnh", upload.upload(file.getBytes(), illustrative));
    }
}
