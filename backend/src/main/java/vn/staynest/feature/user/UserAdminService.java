package vn.staynest.feature.user;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.validation.Validator;
import java.sql.SQLException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.staynest.dto.ResultPageDTO;
import vn.staynest.exception.*;
import vn.staynest.feature.auth.RefreshTokenRepository;
import vn.staynest.feature.user.dto.*;
import vn.staynest.security.SecurityUtil;

@Service
@PreAuthorize("hasRole('ADMIN')")
public class UserAdminService {
    private final UserRepository users;
    private final RefreshTokenRepository tokens;
    private final SecurityUtil security;
    private final EntityManager em;
    private final PasswordEncoder passwords;
    private final Validator validator;

    public UserAdminService(UserRepository users, RefreshTokenRepository tokens, SecurityUtil security,
            EntityManager em, PasswordEncoder passwords,
            Validator validator) {
        this.users = users;
        this.tokens = tokens;
        this.security = security;
        this.em = em;
        this.passwords = passwords;
        this.validator = validator;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED, timeout = 15)
    public AdminUserResponse create(CreateUserRequest request) {
        if (request == null || !validator.validate(request).isEmpty()
                || request.fullName().codePoints().anyMatch(Character::isISOControl)) {
            throw new InvalidRequestException("Thông tin tài khoản không hợp lệ");
        }
        User.UserRole role = request.role() == null ? User.UserRole.GUEST : request.role();
        if (role == User.UserRole.PARTNER) {
            throw new InvalidRequestException("Tạo tài khoản GUEST rồi dùng API tạo hồ sơ Partner");
        }
        User probe = actor();
        requireAdmin(probe);
        String hash = passwords.encode(request.password());
        requireAdmin(lock(probe.getId()));
        if (users.existsByEmail(request.email())) {
            throw new DuplicateResourceException("Email đã được sử dụng");
        }
        User user = new User();
        user.setEmail(request.email());
        user.setFullName(request.fullName());
        user.setPasswordHash(hash);
        user.setRole(role);
        user.setStatus(User.UserStatus.ACTIVE);
        try {
            return AdminUserResponse.fromEntity(users.saveAndFlush(user));
        } catch (DataIntegrityViolationException ex) {
            for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
                if (cause instanceof SQLException sql && sql.getErrorCode() == 1062) {
                    throw new DuplicateResourceException("Email đã được sử dụng");
                }
            }
            throw ex;
        }
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ResultPageDTO<AdminUserResponse> list(int page, int size, User.UserRole role, User.UserStatus status) {
        requireAdmin(actor());
        if (page < 0 || size < 1 || size > 50 || (long) page * size > Integer.MAX_VALUE) {
            throw new InvalidRequestException("Phân trang không hợp lệ");
        }
        Specification<User> scope = (root, query, cb) -> {
            var predicate = cb.conjunction();
            if (role != null) predicate = cb.and(predicate, cb.equal(root.get("role"), role));
            if (status != null) predicate = cb.and(predicate, cb.equal(root.get("status"), status));
            return predicate;
        };
        var result = users.findAll(scope, PageRequest.of(page, size, Sort.by("id").ascending()));
        return ResultPageDTO.of(result.getContent().stream().map(AdminUserResponse::fromEntity).toList(),
                page, size, result.getTotalElements());
    }

    @Transactional(readOnly = true)
    public AdminUserResponse detail(Long id) {
        requireAdmin(actor());
        validateId(id);
        return AdminUserResponse.fromEntity(users.findSnapshotById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy User")));
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED, timeout = 15)
    public AdminUserResponse updateStatus(Long id, UpdateUserStatusRequest request) {
        validateId(id);
        if (request == null || request.status() == null) throw new InvalidRequestException("Thiếu trạng thái User");
        User probe = actor();
        requireAdmin(probe);
        Long actorId = probe.getId();
        User first = lock(Math.min(actorId, id));
        User second = actorId.equals(id) ? first : lock(Math.max(actorId, id));
        User actor = first.getId().equals(actorId) ? first : second;
        User target = first.getId().equals(id) ? first : second;
        requireAdmin(actor);
        if (actorId.equals(id) && request.status() == User.UserStatus.LOCKED) {
            throw new ResourceConflictException("Không thể tự khóa tài khoản quản trị đang sử dụng");
        }
        target.setStatus(request.status());
        if (request.status() == User.UserStatus.LOCKED) {
            for (var token : tokens.findAllByUserIdAndRevokedFalseOrderByIdAsc(id)) {
                token.setRevoked(true);
            }
        }
        users.flush();
        return AdminUserResponse.fromEntity(target);
    }

    private User lock(Long id) {
        User user = users.findById(id).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy User"));
        em.refresh(user, LockModeType.PESSIMISTIC_WRITE);
        return user;
    }

    private User actor() {
        return users.findByEmail(security.getCurrentUserEmail())
                .orElseThrow(() -> new AccessDeniedException("Tài khoản quản trị không còn hợp lệ"));
    }

    private void requireAdmin(User user) {
        if (user.getRole() != User.UserRole.ADMIN || user.getStatus() != User.UserStatus.ACTIVE) {
            throw new AccessDeniedException("Bạn không có quyền quản trị User");
        }
    }

    private void validateId(Long id) {
        if (id == null || id <= 0) throw new InvalidRequestException("User ID phải dương");
    }
}
