package vn.staynest.feature.user;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

import vn.staynest.exception.*;
import vn.staynest.feature.auth.dto.AuthUserResponse;
import vn.staynest.feature.catalog.MediaAssetRepository;
import vn.staynest.security.SecurityUtil;

@Service
public class UserAvatarService {
    private final UserRepository users;
    private final MediaAssetRepository assets;
    private final SecurityUtil security;
    private final EntityManager em;

    public UserAvatarService(
            UserRepository users,
            MediaAssetRepository assets,
            SecurityUtil security,
            EntityManager em) {
        this.users = users;
        this.assets = assets;
        this.security = security;
        this.em = em;
    }

    @PreAuthorize("hasAnyRole('GUEST','PARTNER','ADMIN')")
    @Transactional(
            propagation = Propagation.REQUIRES_NEW,
            isolation = Isolation.READ_COMMITTED,
            timeout = 15)
    public AuthUserResponse attach(Long assetId) {
        var user =
                users.findAuthLockedByEmail(security.getCurrentUserEmail())
                        .orElseThrow(() -> new AccessDeniedException("Tài khoản không hợp lệ"));
        em.refresh(user, LockModeType.PESSIMISTIC_WRITE);
        if (user.getStatus() != User.UserStatus.ACTIVE)
            throw new AccessDeniedException("Tài khoản bị khóa");
        if (assetId == null) {
            user.setAvatar(null);
        } else {
            if (assetId <= 0) throw new InvalidRequestException("Ảnh không hợp lệ");
            var asset =
                    assets.findLockedById(assetId)
                            .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy ảnh"));
            em.refresh(asset, LockModeType.PESSIMISTIC_WRITE);
            if (asset.isDeleting() || !user.getId().equals(asset.getUploadedBy()))
                throw new ResourceNotFoundException("Không tìm thấy ảnh");
            user.setAvatar(asset);
        }
        users.flush();
        return AuthUserResponse.fromEntity(user);
    }
}
