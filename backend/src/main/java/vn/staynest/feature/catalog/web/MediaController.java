package vn.staynest.feature.catalog.web;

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
@RequestMapping(ApiPaths.API)
public class MediaController {
    private final CatalogContentService content;
    private final ObjectStorage storage;

    public MediaController(CatalogContentService content, ObjectStorage storage) {
        this.content = content;
        this.storage = storage;
    }

    @GetMapping("/media/{id}")
    public ResponseEntity<byte[]> image(@PathVariable Long id) {
        var asset = content.visibleAsset(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(asset.getContentType()))
                .header("X-Content-Type-Options", "nosniff")
                .cacheControl(CacheControl.noCache())
                .body(storage.get(asset.getObjectKey()));
    }
}
