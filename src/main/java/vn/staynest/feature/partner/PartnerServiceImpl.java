package vn.staynest.feature.partner;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import vn.staynest.exception.DuplicateResourceException;
import vn.staynest.exception.ResourceNotFoundException;
import vn.staynest.feature.partner.dto.CreatePartnerRequest;
import vn.staynest.feature.partner.dto.PartnerResponse;
import vn.staynest.feature.user.User;
import vn.staynest.feature.user.UserRepository;
import vn.staynest.security.SecurityUtil;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PartnerServiceImpl implements PartnerService {
    private final PartnerRepository partnerRepository;
    private final UserRepository userRepository;
    private final SecurityUtil securityUtil;

    public PartnerServiceImpl(
            PartnerRepository partnerRepository,
            UserRepository userRepository,
            SecurityUtil securityUtil) {
        this.partnerRepository = partnerRepository;
        this.userRepository = userRepository;
        this.securityUtil = securityUtil;
    }

    @Override
    @PreAuthorize("hasRole('ADMIN')") // chan role JWT khong phai admin
    @Transactional(isolation = Isolation.READ_UNCOMMITTED)
    public PartnerResponse create(CreatePartnerRequest request) {
        User actor = userRepository.findByEmail(securityUtil.getCurrentUserEmail())
                .orElseThrow(() -> new AccessDeniedException(
                        "Tài khoản quản trị không còn hợp lệ"));

        if (actor.getRole() != User.UserRole.ADMIN
                || actor.getStatus() != User.UserStatus.ACTIVE) {
            throw new AccessDeniedException("Bạn không có quyền tạo Partner");
        }

        User target = userRepository.findByIdForUpdate(request.userId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy user: " + request.userId()));

        if (partnerRepository.existsByUserId(target.getId())) {
            throw new DuplicateResourceException("User đã có hồ sơ Partner");
        }

        if (target.getRole() == User.UserRole.ADMIN
                || target.getStatus() != User.UserStatus.ACTIVE) {
            throw new AccessDeniedException(
                    "Không thể tạo Partner cho tài hoản AMIN hoặc bị khóa");
        }

        var partner = new Partner();
        partner.setUserId(target.getId());
        partner.setCompanyName(request.companyName().trim());
        partner.setStatus(Partner.PartnerStatus.PENDING); // do backend quyet dinh

        Partner savePartner = partnerRepository.saveAndFlush(partner);

        target.setRole(User.UserRole.PARTNER);
        userRepository.save(target); // cung transaction voi tao partner

        return PartnerResponse.fromEntity(savePartner); // chi mapping
    }
}
