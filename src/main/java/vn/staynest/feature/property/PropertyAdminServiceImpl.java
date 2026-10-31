package vn.staynest.feature.property;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockTimeoutException;
import jakarta.persistence.PessimisticLockException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.staynest.dto.ResultPageDTO;
import vn.staynest.exception.InvalidRequestException;
import vn.staynest.exception.ResourceConflictException;
import vn.staynest.exception.ResourceNotFoundException;
import vn.staynest.feature.partner.Partner;
import vn.staynest.feature.partner.PartnerRepository;
import vn.staynest.feature.property.dto.PropertyAdminResponse;
import vn.staynest.feature.property.dto.RejectPropertyRequest;
import vn.staynest.feature.user.User;
import vn.staynest.feature.user.UserRepository;
import vn.staynest.security.SecurityUtil;

@Service
public class PropertyAdminServiceImpl implements PropertyAdminService {
    private final PropertyRepository propertyRepository;
    private final PartnerRepository partnerRepository;
    private final UserRepository userRepository;
    private final SecurityUtil securityUtil;
    private final EntityManager entityManager;

    public PropertyAdminServiceImpl(PropertyRepository propertyRepository, PartnerRepository partnerRepository,
            UserRepository userRepository, SecurityUtil securityUtil, EntityManager entityManager) {
        this.propertyRepository = propertyRepository;
        this.partnerRepository = partnerRepository;
        this.userRepository = userRepository;
        this.securityUtil = securityUtil;
        this.entityManager = entityManager;
    }

    @Override
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public ResultPageDTO<PropertyAdminResponse> list(int page, int size, Property.PropertyStatus status,
            Long partnerId) {
        requireActiveAdmin();
        if (page < 0 || size < 1 || size > 50) {
            throw new InvalidRequestException("page phải >= 0; size từ 1 đến 50");
        }
        if (partnerId != null && partnerId <= 0) {
            throw new InvalidRequestException("partnerId phải là số dương");
        }
        if (partnerId != null && !partnerRepository.existsById(partnerId)) {
            throw new ResourceNotFoundException("Không tìm thấy Partner: " + partnerId);
        }

        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id"));
        Page<Property> result;
        if (status != null && partnerId != null) {
            result = propertyRepository.findAllByStatusAndPartner_Id(status, partnerId, pageable);
        } else if (status != null) {
            result = propertyRepository.findAllByStatus(status, pageable);
        } else if (partnerId != null) {
            result = propertyRepository.findAllByPartner_Id(partnerId, pageable);
        } else {
            result = propertyRepository.findAll(pageable);
        }
        var content = result.getContent().stream().map(PropertyAdminResponse::fromEntity).toList();
        return ResultPageDTO.of(content, result.getNumber(), result.getSize(), result.getTotalElements());
    }

    @Override
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PropertyAdminResponse approve(Long id) {
        requireActiveAdmin();
        return moderate(id, Property.PropertyStatus.ACTIVE, null);
    }

    @Override
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PropertyAdminResponse reject(Long id, RejectPropertyRequest request) {
        requireActiveAdmin();
        if (request == null || request.reason() == null || request.reason().isBlank()
                || request.reason().length() > 1000) {
            throw new InvalidRequestException("Lý do từ chối phải có nội dung và tối đa 1000 ký tự");
        }
        return moderate(id, Property.PropertyStatus.REJECTED, request.reason().trim());
    }

    private PropertyAdminResponse moderate(Long id, Property.PropertyStatus target, String note) {
        if (id == null || id <= 0) {
            throw new InvalidRequestException("id phải là số dương");
        }
        try {
            Property candidate = propertyRepository.findById(id)
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chỗ nghỉ"));
            Long partnerId = candidate.getPartner().getId();

            // Lock parent before child, compatible with create and Partner status updates.
            Partner partner = partnerRepository.findLockedById(partnerId)
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy Partner"));
            entityManager.refresh(partner);
            Property property = propertyRepository.findLockedById(id)
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chỗ nghỉ"));
            // The initial findById may already have placed a stale instance in this
            // context.
            entityManager.refresh(property);

            if (!partnerId.equals(property.getPartner().getId())) {
                throw new ResourceConflictException("Chủ sở hữu chỗ nghỉ đã thay đổi, hãy thử lại");
            }
            if (property.getStatus() != Property.PropertyStatus.PENDING) {
                throw new ResourceConflictException("Chỉ chỗ nghỉ PENDING mới được duyệt hoặc từ chối");
            }
            if (target == Property.PropertyStatus.ACTIVE && partner.getStatus() != Partner.PartnerStatus.ACTIVE) {
                throw new ResourceConflictException("Partner phải ACTIVE trước khi duyệt chỗ nghỉ");
            }

            property.setStatus(target);
            if (target == Property.PropertyStatus.ACTIVE) {
                property.markPublished();
            }
            property.setModerationNote(note);
            propertyRepository.flush();
            return PropertyAdminResponse.fromEntity(property);
        } catch (PessimisticLockingFailureException | PessimisticLockException | LockTimeoutException ex) {
            throw new ResourceConflictException("Chỗ nghỉ đang được xử lý, vui lòng thử lại", ex);
        }
    }

    private void requireActiveAdmin() {
        User actor = userRepository.findByEmail(securityUtil.getCurrentUserEmail())
                .orElseThrow(() -> new AccessDeniedException("Tài khoản quản trị không còn hợp lệ"));
        if (actor.getRole() != User.UserRole.ADMIN || actor.getStatus() != User.UserStatus.ACTIVE) {
            throw new AccessDeniedException("Bạn không có quyền kiểm duyệt chỗ nghỉ");
        }
    }
}
