package vn.staynest.feature.user;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import vn.staynest.exception.InvalidRequestException;
import vn.staynest.feature.auth.dto.AuthUserResponse;
import vn.staynest.feature.user.dto.UpdateProfileRequest;
import vn.staynest.security.SecurityUtil;

@Service
public class UserProfileService {
    private final UserRepository users;
    private final SecurityUtil security;
    private final EntityManager em;

    public UserProfileService(UserRepository users, SecurityUtil security, EntityManager em) {
        this.users = users;
        this.security = security;
        this.em = em;
    }

    @PreAuthorize("hasAnyRole('GUEST','PARTNER','ADMIN')")
    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED, timeout = 15)
    public AuthUserResponse update(UpdateProfileRequest request) {
        String name = normalizeName(request);
        String email = security.getCurrentUserEmail();
        User user = users.findAuthLockedByEmail(email)
                .orElseThrow(() -> new AccessDeniedException("Tài khoản không còn hợp lệ"));
        em.refresh(user, LockModeType.PESSIMISTIC_WRITE);
        if (!email.equals(user.getEmail()) || user.getStatus() != User.UserStatus.ACTIVE) {
            throw new AccessDeniedException("Tài khoản không còn hợp lệ");
        }
        user.setFullName(name);
        users.flush();
        return AuthUserResponse.fromEntity(user);
    }

    private String normalizeName(UpdateProfileRequest request) {
        if (request == null || request.fullName() == null) {
            throw new InvalidRequestException("Thiếu họ tên");
        }
        String input = request.fullName();
        String name = input.strip();
        if (input.length() > 150 || name.length() < 2
                || name.codePoints().anyMatch(Character::isISOControl)) {
            throw new InvalidRequestException("Họ tên phải từ 2–150 ký tự và không chứa ký tự điều khiển");
        }
        return name;
    }
}
