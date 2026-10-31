package vn.staynest.feature.property;

import java.util.Objects;
import java.util.function.Function;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockTimeoutException;
import jakarta.persistence.PessimisticLockException;
import jakarta.validation.Validator;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.staynest.exception.*;
import vn.staynest.feature.partner.Partner;
import vn.staynest.feature.partner.PartnerRepository;
import vn.staynest.feature.property.dto.PropertyResponse;
import vn.staynest.feature.property.dto.UpdatePropertyRequest;
import vn.staynest.feature.user.User;
import vn.staynest.feature.user.UserRepository;
import vn.staynest.security.SecurityUtil;

@Service
@PreAuthorize("hasAnyRole('PARTNER', 'ADMIN')")
@Transactional(isolation = Isolation.READ_COMMITTED)
public class PropertyLifecycleServiceImpl implements PropertyLifecycleService {
    private final PropertyRepository properties;
    private final PartnerRepository partners;
    private final UserRepository users;
    private final SecurityUtil security;
    private final EntityManager entityManager;
    private final Validator validator;

    public PropertyLifecycleServiceImpl(PropertyRepository properties, PartnerRepository partners,
            UserRepository users, SecurityUtil security, EntityManager entityManager, Validator validator) {
        this.properties = properties;
        this.partners = partners;
        this.users = users;
        this.security = security;
        this.entityManager = entityManager;
        this.validator = validator;
    }

    @Override
    public PropertyResponse update(Long id, UpdatePropertyRequest request) {
        return mutate(id, property -> {
            if (request == null || !validator.validate(request).isEmpty()) {
                throw new InvalidRequestException("Thông tin chỗ nghỉ không hợp lệ");
            }
            boolean active = property.getStatus() == Property.PropertyStatus.ACTIVE;
                                                                                            
                     
            boolean reviewRequired = !Objects.equals(property.getAddress(), request.address().trim())
                    || property.getPropertyType() != request.propertyType()
                    || !Objects.equals(property.getCity(), request.city().trim())
                    || !sameNumber(property.getLatitude(), request.latitude())
                    || !sameNumber(property.getLongitude(), request.longitude());
            if (active) {
                property.markPublished();
            }
            property.setName(request.name().trim());
            property.setPropertyType(request.propertyType());
            property.setStarRating(request.starRating());
            property.setCity(request.city().trim());
            property.setAddress(request.address().trim());
            property.setLatitude(request.latitude());
            property.setLongitude(request.longitude());
            property.setDescription(request.description() == null ? null : request.description().trim());
            if (active && reviewRequired) {
                property.setStatus(Property.PropertyStatus.PENDING);
                property.setModerationNote(null);
            }
            properties.flush();
            return PropertyResponse.fromEntity(property);
        });
    }

    @Override
    public PropertyResponse submit(Long id) {
        return mutate(id, property -> {
            if (property.getStatus() != Property.PropertyStatus.REJECTED
                    && property.getStatus() != Property.PropertyStatus.INACTIVE) {
                throw new ResourceConflictException("Chỉ REJECTED hoặc INACTIVE mới được gửi duyệt lại");
            }
            if (property.getStatus() == Property.PropertyStatus.INACTIVE) {
                property.markPublished();
            }
            property.setStatus(Property.PropertyStatus.PENDING);
            property.setModerationNote(null);
            properties.flush();
            return PropertyResponse.fromEntity(property);
        });
    }

    @Override
    public PropertyResponse deactivate(Long id) {
        return mutate(id, property -> {
            if (property.getStatus() != Property.PropertyStatus.ACTIVE) {
                throw new ResourceConflictException("Chỉ chỗ nghỉ ACTIVE mới được ngừng hiển thị");
            }
            property.markPublished();
            property.setStatus(Property.PropertyStatus.INACTIVE);
            properties.flush();
            return PropertyResponse.fromEntity(property);
        });
    }

    @Override
    public void delete(Long id) {
        mutate(id, property -> {
            if ((property.getStatus() != Property.PropertyStatus.PENDING
                    && property.getStatus() != Property.PropertyStatus.REJECTED)
                    || !Boolean.FALSE.equals(property.getEverPublished())) {
                throw new ResourceConflictException(
                        "Chỉ bản nháp chưa từng công khai và chưa được tham chiếu mới được xóa");
            }
            try {
                properties.delete(property);
                properties.flush();                                                           
            } catch (DataIntegrityViolationException ex) {
                throw new ResourceConflictException("Chỗ nghỉ đang được tham chiếu, không thể xóa", ex);
            }
            return null;
        });
    }

    private <T> T mutate(Long id, Function<Property, T> operation) {
        User actor = users.findByEmail(security.getCurrentUserEmail())
                .orElseThrow(() -> new AccessDeniedException("Tài khoản không còn hợp lệ"));
        if (actor.getStatus() != User.UserStatus.ACTIVE
                || (actor.getRole() != User.UserRole.ADMIN && actor.getRole() != User.UserRole.PARTNER)) {
            throw new AccessDeniedException("Bạn không có quyền quản lý chỗ nghỉ");
        }
        if (id == null || id <= 0) {
            throw new InvalidRequestException("id phải là số dương");
        }
        try {
            Property candidate = properties.findById(id).orElseThrow(this::notFound);
            Long partnerId = candidate.getPartner().getId();
                                                                                       
                     
            requireOwner(actor, candidate.getPartner());
            Partner partner = partners.findLockedById(partnerId).orElseThrow(this::notFound);
            entityManager.refresh(partner);
            requireOwner(actor, partner);
            if (partner.getStatus() != Partner.PartnerStatus.ACTIVE) {
                if (actor.getRole() == User.UserRole.ADMIN) {
                    throw new ResourceConflictException("Partner phải ACTIVE để quản lý nội dung chỗ nghỉ");
                }
                throw new AccessDeniedException("Hồ sơ Partner phải ACTIVE");
            }
            Property property = properties.findLockedById(id).orElseThrow(this::notFound);
            entityManager.refresh(property);
            if (!partnerId.equals(property.getPartner().getId())) {
                throw new ResourceConflictException("Chủ sở hữu đã thay đổi, hãy thử lại");
            }
            requireOwner(actor, property.getPartner());
            return operation.apply(property);
        } catch (PessimisticLockingFailureException | PessimisticLockException | LockTimeoutException ex) {
            throw new ResourceConflictException("Chỗ nghỉ đang được xử lý, vui lòng thử lại", ex);
        }
    }

    private void requireOwner(User actor, Partner partner) {
        if (actor.getRole() != User.UserRole.ADMIN && !actor.getId().equals(partner.getUserId())) {
            throw notFound();
        }
    }

    private ResourceNotFoundException notFound() {
        return new ResourceNotFoundException("Không tìm thấy chỗ nghỉ");
    }

    private static boolean sameNumber(java.math.BigDecimal left, java.math.BigDecimal right) {
        return left == null ? right == null : right != null && left.compareTo(right) == 0;
    }
}
