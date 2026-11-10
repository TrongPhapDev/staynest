package vn.staynest.feature.property;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;
import vn.staynest.dto.ResultPageDTO;
import vn.staynest.exception.InvalidRequestException;
import vn.staynest.exception.ResourceConflictException;
import vn.staynest.exception.ResourceNotFoundException;
import vn.staynest.feature.partneraccount.Partner;
import vn.staynest.feature.partneraccount.PartnerRepository;
import vn.staynest.feature.property.dto.CreatePropertyRequest;
import vn.staynest.feature.property.dto.PropertyResponse;
import vn.staynest.feature.user.User;
import vn.staynest.feature.user.UserRepository;
import vn.staynest.security.SecurityUtil;

@Service
public class PropertyService {
    private final PropertyRepository propertyRepository;
    private final PartnerRepository partnerRepository;
    private final UserRepository userRepository;
    private final SecurityUtil securityUtil;
    private final EntityManager entityManager;

    public PropertyService(PropertyRepository propertyRepository, PartnerRepository partnerRepository,
            UserRepository userRepository, SecurityUtil securityUtil, EntityManager entityManager) {
        this.propertyRepository = propertyRepository;
        this.partnerRepository = partnerRepository;
        this.userRepository = userRepository;
        this.securityUtil = securityUtil;
        this.entityManager = entityManager;
    }

    @PreAuthorize("hasAnyRole('PARTNER', 'ADMIN')")
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PropertyResponse create(CreatePropertyRequest request) {
        User actor = userRepository.findByEmail(securityUtil.getCurrentUserEmail())
                .orElseThrow(() -> new AccessDeniedException("Tài khoản không còn hợp lệ"));
        if (actor.getStatus() != User.UserStatus.ACTIVE
                || (actor.getRole() != User.UserRole.PARTNER
                        && actor.getRole() != User.UserRole.ADMIN)) {
            throw new AccessDeniedException("Bạn không có quyền tạo chỗ nghỉ");
        }

        Partner partner = resolvePartner(actor, request.partnerId());

        Property property = new Property();
        property.setPartner(partner);
        property.setName(request.name().trim());
        property.setPropertyType(request.propertyType());
        property.setStarRating(request.starRating());
        property.setCity(request.city().trim());
        property.setAddress(request.address().trim());
        property.setLatitude(request.latitude());
        property.setLongitude(request.longitude());
        property.setDescription(request.description() == null
                ? null
                : request.description().trim());
        property.setStatus(Property.PropertyStatus.PENDING);

        Property saved = propertyRepository.saveAndFlush(property);
        return PropertyResponse.fromEntity(saved);
    }

    @PreAuthorize("hasAnyRole('PARTNER', 'ADMIN')")
    @Transactional(readOnly = true)
    public ResultPageDTO<PropertyResponse> listMine(int page, int size, Long partnerId) {
        User actor = requireActiveCatalogActor();
        if (page < 0 || size < 1 || size > 50) {
            throw new InvalidRequestException("page phải >= 0; size từ 1 đến 50");
        }
        if (partnerId != null && partnerId <= 0) {
            throw new InvalidRequestException("partnerId phải là số dương");
        }

        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id"));
        Page<Property> result;
        if (actor.getRole() == User.UserRole.ADMIN) {
            if (partnerId != null && !partnerRepository.existsById(partnerId)) {
                throw new ResourceNotFoundException("Không tìm thấy Partner: " + partnerId);
            }
            result = partnerId == null
                    ? propertyRepository.findAll(pageable)
                    : propertyRepository.findAllByPartner_Id(partnerId, pageable);
        } else {
            if (partnerId != null) {
                throw new InvalidRequestException("Partner không được chỉ định partnerId");
            }
            Partner partner = requireOwnActivePartner(actor);
            result = propertyRepository.findAllByPartner_Id(partner.getId(), pageable);
        }

        var content = result.getContent().stream()
                .map(PropertyResponse::fromEntity)
                .toList();
        return ResultPageDTO.of(content, result.getNumber(), result.getSize(), result.getTotalElements());
    }

    @PreAuthorize("hasAnyRole('PARTNER', 'ADMIN')")
    @Transactional(readOnly = true)
    public PropertyResponse getMineById(Long id) {
        User actor = requireActiveCatalogActor();
        if (id == null || id <= 0) {
            throw new InvalidRequestException("id phải là số dương");
        }

        Property property;
        if (actor.getRole() == User.UserRole.ADMIN) {
            property = propertyRepository.findById(id)
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chỗ nghỉ"));
        } else {
            Partner partner = requireOwnActivePartner(actor);
            property = propertyRepository.findByIdAndPartner_Id(id, partner.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chỗ nghỉ"));
        }
        return PropertyResponse.fromEntity(property);
    }

    @PreAuthorize("hasRole('PARTNER')")
    @Transactional(readOnly = true)
    public PropertyResponse getOwnedByPartner(Long id) {
        User actor = requireActiveCatalogActor();
        if (actor.getRole() != User.UserRole.PARTNER) {
            throw new AccessDeniedException("Chỉ đối tác được xem báo cáo chỗ nghỉ");
        }
        if (id == null || id <= 0) {
            throw new InvalidRequestException("id phải là số dương");
        }
        Partner partner = requireOwnActivePartner(actor);
        return propertyRepository.findByIdAndPartner_Id(id, partner.getId())
                .map(PropertyResponse::fromEntity)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chỗ nghỉ"));
    }

    private User requireActiveCatalogActor() {
        User actor = userRepository.findByEmail(securityUtil.getCurrentUserEmail())
                .orElseThrow(() -> new AccessDeniedException("Tài khoản không còn hợp lệ"));
        if (actor.getStatus() != User.UserStatus.ACTIVE
                || (actor.getRole() != User.UserRole.PARTNER
                        && actor.getRole() != User.UserRole.ADMIN)) {
            throw new AccessDeniedException("Bạn không có quyền xem danh mục quản lý");
        }
        return actor;
    }

    private Partner requireOwnActivePartner(User actor) {
        Partner partner = partnerRepository.findByUserId(actor.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Bạn chưa có hồ sơ Partner"));
        if (partner.getStatus() != Partner.PartnerStatus.ACTIVE) {
            throw new AccessDeniedException("Hồ sơ Partner chưa được kích hoạt hoặc đã bị đình chỉ");
        }
        return partner;
    }

    private Partner resolvePartner(User actor, Long requestedPartnerId) {
        boolean admin = actor.getRole() == User.UserRole.ADMIN;

        Long ownerUserId;

        if (admin) {
            if (requestedPartnerId == null) {
                throw new InvalidRequestException("Admin cần gửi partnerId");
            }
            Partner candidate = partnerRepository.findById(requestedPartnerId)
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Không tìm thấy Partner: " + requestedPartnerId));
            ownerUserId = candidate.getUserId();
        } else {
            if (requestedPartnerId != null) {
                throw new InvalidRequestException("Partner không được chỉ định partnerId");
            }
            ownerUserId = actor.getId();
        }

        User owner = userRepository.findById(ownerUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy User chủ sở hữu"));
        entityManager.refresh(owner);

        if (owner.getRole() != User.UserRole.PARTNER
                || owner.getStatus() != User.UserStatus.ACTIVE) {
            if (admin) {
                throw new ResourceConflictException("User chủ sở hữu phải còn PARTNER và ACTIVE");
            }
            throw new AccessDeniedException("Tài khoản Partner không còn quyền hoạt động");
        }

        Partner partner = admin
                ? partnerRepository.findLockedById(requestedPartnerId)
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy Partner"))
                : partnerRepository.findLockedByUserId(owner.getId())
                        .orElseThrow(() -> new ResourceNotFoundException("Bạn chưa có hồ sơ Partner"));
        entityManager.refresh(partner);

        if (!owner.getId().equals(partner.getUserId())) {
            throw new ResourceConflictException("Chủ sở hữu Partner đã thay đổi, hãy thử lại");
        }
        if (partner.getStatus() != Partner.PartnerStatus.ACTIVE) {
            if (admin) {
                throw new ResourceConflictException("Partner được chọn chưa ACTIVE");
            }
            throw new AccessDeniedException("Hồ sơ Partner chưa được kích hoạt hoặc đã bị đình chỉ");
        }
        return partner;
    }
}
