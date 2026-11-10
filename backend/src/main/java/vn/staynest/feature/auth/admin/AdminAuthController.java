package vn.staynest.feature.auth.admin;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.staynest.feature.auth.AuthPortal;
import vn.staynest.feature.auth.AuthService;
import vn.staynest.feature.auth.web.RoleAuthController;
import vn.staynest.security.ApiPaths;

@RestController
@RequestMapping(ApiPaths.AUTH_ADMIN)
public class AdminAuthController extends RoleAuthController {
    public AdminAuthController(AuthService service) { super(service, AuthPortal.ADMIN); }
}
