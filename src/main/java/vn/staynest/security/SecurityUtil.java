package vn.staynest.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import vn.staynest.exception.ResourceNotFoundException;

/**
 * Utility để lấy thông tin user hiện tại từ SecurityContext.
 * Dùng trong Service layer khi cần biết ai đang thực hiện hành động.
 */
@Component
public class SecurityUtil {

    /**
     * Lấy email của user đang đăng nhập (từ JWT subject claim).
     *
     * @return email string
     * @throws ResourceNotFoundException nếu không có authentication
     */
    public String getCurrentUserEmail() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResourceNotFoundException("Không tìm thấy thông tin xác thực");
        }

        // Principal trong OAuth2 Resource Server mode là Jwt object
        if (authentication.getPrincipal() instanceof Jwt jwt) {
            return jwt.getSubject(); // "sub" claim = email (set trong AuthServiceImpl)
        }

        // Fallback: khi dùng UsernamePasswordAuthentication (test / basic auth)
        return authentication.getName();
    }

    /**
     * Lấy userId của user đang đăng nhập (từ JWT claim "userId").
     *
     * @return userId Long
     */
    public Long getCurrentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResourceNotFoundException("Không tìm thấy thông tin xác thực");
        }

        if (authentication.getPrincipal() instanceof Jwt jwt) {
            // AuthServiceImpl set claim "userId" khi tạo token
            return jwt.getClaim("userId");
        }

        throw new ResourceNotFoundException("Không đọc được userId từ token");
    }

    /**
     * Lấy role của user đang đăng nhập (từ JWT claim "role").
     *
     * @return role string (VD: "GUEST", "PARTNER", "ADMIN")
     */
    public String getCurrentUserRole() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResourceNotFoundException("Không tìm thấy thông tin xác thực");
        }

        if (authentication.getPrincipal() instanceof Jwt jwt) {
            return jwt.getClaim("role");
        }

        throw new ResourceNotFoundException("Không đọc được role từ token");
    }
}
