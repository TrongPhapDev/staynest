package vn.staynest.feature.auth.guest;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import jakarta.validation.Valid;
import vn.staynest.dto.ApiResponse;
import vn.staynest.feature.auth.dto.RegisterRequest;
import vn.staynest.feature.auth.dto.RegisterResponse;
import org.springframework.web.bind.annotation.RestController;
import vn.staynest.feature.auth.AuthPortal;
import vn.staynest.feature.auth.AuthService;
import vn.staynest.feature.auth.web.RoleAuthController;
import vn.staynest.security.ApiPaths;

@RestController
@RequestMapping(ApiPaths.AUTH_GUEST)
public class GuestAuthController extends RoleAuthController {
    public GuestAuthController(AuthService service) { super(service, AuthPortal.GUEST); }

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<RegisterResponse>> register(
            @Valid @RequestBody RegisterRequest input) {
        return ResponseEntity.status(201).cacheControl(CacheControl.noStore())
                .body(ApiResponse.created("Đăng ký thành công", service.register(input)));
    }
}
