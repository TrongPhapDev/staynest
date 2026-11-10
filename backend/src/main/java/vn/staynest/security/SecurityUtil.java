package vn.staynest.security;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

@Component
public class SecurityUtil {
    private Authentication authentication() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken)
            throw new BadCredentialsException("Thiếu thông tin xác thực");
        return auth;
    }

    private Jwt jwt() {
        if (authentication().getPrincipal() instanceof Jwt token) return token;
        throw new BadCredentialsException("Không có JWT hợp lệ");
    }

    public String getCurrentUserEmail() {
        var auth = authentication();
        String email =
                auth.getPrincipal() instanceof Jwt token ? token.getSubject() : auth.getName();
        if (email == null || email.isBlank())
            throw new BadCredentialsException("Thiếu thông tin xác thực");
        return email;
    }

    public Long getCurrentUserId() {
        try {
            long id = Long.parseLong(String.valueOf(jwt().getClaims().get("userId")));
            if (id <= 0) throw new NumberFormatException();
            return id;
        } catch (NumberFormatException ex) {
            throw new BadCredentialsException("JWT thiếu userId hợp lệ");
        }
    }

    public String getCurrentUserRole() {
        String role = jwt().getClaimAsString("role");
        if (role == null || !java.util.Set.of("GUEST", "PARTNER", "ADMIN").contains(role))
            throw new BadCredentialsException("JWT thiếu role hợp lệ");
        return role;
    }
}
