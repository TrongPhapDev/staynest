package vn.staynest.feature.catalog;

import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.server.ResponseStatusException;

import vn.staynest.dto.ApiResponse;

@RestControllerAdvice(assignableTypes = {
    vn.staynest.feature.catalog.partner.CatalogContentPartnerController.class,
    vn.staynest.feature.catalog.catalog.CatalogContentPublicController.class,
    vn.staynest.feature.catalog.web.MediaController.class
})
@Order(-1)
public class CatalogExceptionHandler {
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<?> storage(ResponseStatusException ex) {
        return ResponseEntity.status(ex.getStatusCode())
                .body(ApiResponse.error(ex.getStatusCode().value(), ex.getReason()));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<?> size() {
        return ResponseEntity.status(413)
                .body(ApiResponse.error(413, "Ảnh vượt quá dung lượng cho phép"));
    }
}
