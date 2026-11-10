package vn.staynest.feature.auth.partner;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.staynest.feature.auth.AuthPortal;
import vn.staynest.feature.auth.AuthService;
import vn.staynest.feature.auth.web.RoleAuthController;
import vn.staynest.security.ApiPaths;

@RestController
@RequestMapping(ApiPaths.AUTH_PARTNER)
public class PartnerAuthController extends RoleAuthController {
    public PartnerAuthController(AuthService service) { super(service, AuthPortal.PARTNER); }
}
