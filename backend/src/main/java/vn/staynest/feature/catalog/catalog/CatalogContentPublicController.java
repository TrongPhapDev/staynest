package vn.staynest.feature.catalog.catalog;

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
@RequestMapping(ApiPaths.PUBLIC)
public class CatalogContentPublicController {
    private final CatalogContentService content;
    private final SiteMediaRepository site;

    public CatalogContentPublicController(CatalogContentService content, SiteMediaRepository site) {
        this.content = content;
        this.site = site;
    }

    @GetMapping("/properties/{id}/experience")
    public ApiResponse<?> read(@PathVariable Long id) {
        return ApiResponse.success("Thông tin chỗ nghỉ", content.read(id, false));
    }

    @GetMapping("/amenities")
    public ApiResponse<?> facilities() {
        return ApiResponse.success("Danh sách tiện nghi", content.facilities());
    }

    @GetMapping("/site-content")
    @Transactional(readOnly = true)
    public ApiResponse<?> site() {
        var result = new LinkedHashMap<String, CatalogContentService.Photo>();
        site.findAll()
                .forEach(
                        s ->
                                result.put(
                                        s.getSlot(),
                                        CatalogContentService.photo(s.getAsset(), s.getSlot())));
        return ApiResponse.success("Nội dung trang", result);
    }
}
