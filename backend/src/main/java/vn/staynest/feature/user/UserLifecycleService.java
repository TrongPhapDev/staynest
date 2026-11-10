package vn.staynest.feature.user;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

import vn.staynest.exception.*;
import vn.staynest.feature.auth.RefreshTokenRepository;
import vn.staynest.feature.booking.BookingRepository;
import vn.staynest.feature.catalog.MediaAssetRepository;
import vn.staynest.feature.partneraccount.PartnerRepository;
import vn.staynest.feature.user.dto.*;
import vn.staynest.security.SecurityUtil;

@Service
@PreAuthorize("hasRole('ADMIN')")
public class UserLifecycleService {
    private final UserRepository users;
    private final RefreshTokenRepository tokens;
    private final PartnerRepository partners;
    private final MediaAssetRepository media;
    private final BookingRepository bookings;
    private final SecurityUtil security;
    private final EntityManager em;

    public UserLifecycleService(
            UserRepository users,
            RefreshTokenRepository tokens,
            PartnerRepository partners,
            MediaAssetRepository media,
            BookingRepository bookings,
            SecurityUtil security,
            EntityManager em) {
        this.users = users;
        this.tokens = tokens;
        this.partners = partners;
        this.media = media;
        this.bookings = bookings;
        this.security = security;
        this.em = em;
    }

    private User target(Long id) {
        if (id == null || id <= 0) throw new InvalidRequestException("User ID phải dương");
        var probe =
                users.findByEmail(security.getCurrentUserEmail())
                        .orElseThrow(() -> new AccessDeniedException("Tài khoản không hợp lệ"));
        User first = lock(Math.min(probe.getId(), id));
        User second = probe.getId().equals(id) ? first : lock(Math.max(probe.getId(), id));
        User actor = first.getId().equals(probe.getId()) ? first : second;
        if (actor.getRole() != User.UserRole.ADMIN || actor.getStatus() != User.UserStatus.ACTIVE)
            throw new AccessDeniedException("Tài khoản không có quyền quản trị");
        if (actor.getId().equals(id))
            throw new ResourceConflictException("Không tự xóa hoặc đổi quyền tài khoản đang dùng");
        return first.getId().equals(id) ? first : second;
    }

    private User lock(Long id) {
        var user =
                users.findById(id)
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy User"));
        em.refresh(user, LockModeType.PESSIMISTIC_WRITE);
        return user;
    }

    @Transactional(
            propagation = Propagation.REQUIRES_NEW,
            isolation = Isolation.READ_COMMITTED,
            timeout = 15)
    public AdminUserResponse role(Long id, UpdateUserRoleRequest request) {
        if (request == null || request.role() == null)
            throw new InvalidRequestException("Thiếu role");
        User user = target(id);
        if (request.role() == User.UserRole.PARTNER
                || user.getRole() == User.UserRole.PARTNER
                || partners.existsByUserId(id))
            throw new ResourceConflictException(
                    "Quản lý quyền Partner qua hồ sơ Partner để giữ quan hệ nhất quán");
        if (user.getRole() != request.role()) {
            user.setRole(request.role());
            for (var token : tokens.findAllByUserIdAndRevokedFalseOrderByIdAsc(id))
                token.setRevoked(true);
        }
        users.flush();
        return AdminUserResponse.fromEntity(user);
    }

    @Transactional(
            propagation = Propagation.REQUIRES_NEW,
            isolation = Isolation.READ_COMMITTED,
            timeout = 15)
    public void delete(Long id) {
        User user = target(id);
        if (user.getStatus() != User.UserStatus.LOCKED)
            throw new ResourceConflictException("Khóa tài khoản trước khi xóa");
        if (partners.existsByUserId(id)
                || bookings.existsByUser_Id(id)
                || media.existsByUploadedBy(id))
            throw new ResourceConflictException(
                    "User có dữ liệu liên quan; hãy giữ trạng thái LOCKED");
        try {
            tokens.deleteAllByUserId(id);
            users.delete(user);
            users.flush();
        } catch (org.springframework.dao.DataIntegrityViolationException ex) {
            throw new ResourceConflictException("User có dữ liệu liên quan, không thể xóa", ex);
        }
    }
}
