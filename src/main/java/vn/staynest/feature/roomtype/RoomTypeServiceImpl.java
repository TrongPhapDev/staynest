package vn.staynest.feature.roomtype;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockTimeoutException;
import jakarta.persistence.PessimisticLockException;
import jakarta.validation.Validator;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.dao.DataIntegrityViolationException;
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
import vn.staynest.feature.property.Property;
import vn.staynest.feature.property.PropertyRepository;
import vn.staynest.feature.roomtype.dto.CreateRoomTypeRequest;
import vn.staynest.feature.roomtype.dto.RoomTypeResponse;
import vn.staynest.feature.user.User;
import vn.staynest.feature.user.UserRepository;
import vn.staynest.security.SecurityUtil;

@Service
@PreAuthorize("hasAnyRole('PARTNER', 'ADMIN')")
public class RoomTypeServiceImpl implements RoomTypeService {
    private final RoomTypeRepository rooms;
    private final PropertyRepository properties;
    private final PartnerRepository partners;
    private final UserRepository users;
    private final SecurityUtil security;
    private final EntityManager entityManager;
    private final Validator validator;

    public RoomTypeServiceImpl(RoomTypeRepository rooms, PropertyRepository properties, PartnerRepository partners,
            UserRepository users, SecurityUtil security, EntityManager entityManager, Validator validator) {
        this.rooms = rooms;
        this.properties = properties;
        this.partners = partners;
        this.users = users;
        this.security = security;
        this.entityManager = entityManager;
        this.validator = validator;
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public RoomTypeResponse create(CreateRoomTypeRequest request) {
        User actor = requireActor();
        if (request == null || !validator.validate(request).isEmpty()) {
            throw new InvalidRequestException("Thông tin loại phòng không hợp lệ");
        }
        try {
            Property candidate = properties.findById(request.propertyId()).orElseThrow(this::notFound);
            requireOwner(actor, candidate.getPartner());
            Long partnerId = candidate.getPartner().getId();
            // Same parent -> child order as Property lifecycle and moderation.
            Partner partner = partners.findLockedById(partnerId).orElseThrow(this::notFound);
            entityManager.refresh(partner);
            requireOwner(actor, partner);
            requireActivePartner(actor, partner);
            Property property = properties.findLockedById(request.propertyId()).orElseThrow(this::notFound);
            entityManager.refresh(property);
            if (!partnerId.equals(property.getPartner().getId())) {
                throw new ResourceConflictException("Chủ sở hữu chỗ nghỉ đã thay đổi, hãy thử lại");
            }
            requireOwner(actor, property.getPartner());

            RoomType room = new RoomType();
            room.setProperty(property);
            room.setName(request.name().trim());
            room.setDescription(request.description() == null ? null : request.description().trim());
            room.setMaxAdults(request.maxAdults());
            room.setMaxChildren(request.maxChildren());
            room.setBasePrice(request.basePrice().setScale(0));
            room.setStatus(request.status());
            return RoomTypeResponse.fromEntity(rooms.saveAndFlush(room));
        } catch (PessimisticLockingFailureException | PessimisticLockException | LockTimeoutException ex) {
            throw new ResourceConflictException("Chỗ nghỉ đang được xử lý, vui lòng thử lại", ex);
        } catch (DataIntegrityViolationException ex) {
            throw new ResourceConflictException("Không thể tạo loại phòng với dữ liệu hiện tại, hãy tải lại chỗ nghỉ",
                    ex);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public ResultPageDTO<RoomTypeResponse> listMine(Long propertyId, int page, int size) {
        User actor = requireActor();
        if (propertyId == null || propertyId <= 0 || page < 0 || size < 1 || size > 50) {
            throw new InvalidRequestException("propertyId phải dương; page >= 0; size từ 1 đến 50");
        }
        Property property = properties.findById(propertyId).orElseThrow(this::notFound);
        requireOwner(actor, property.getPartner());
        // Admin may inspect a suspended Partner's data; write operations still require
        // ACTIVE.
        if (actor.getRole() != User.UserRole.ADMIN) {
            requireActivePartner(actor, property.getPartner());
        }
        var result = rooms.findAllByProperty_Id(propertyId,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id")));
        var content = result.getContent().stream().map(RoomTypeResponse::fromEntity).toList();
        return ResultPageDTO.of(content, result.getNumber(), result.getSize(), result.getTotalElements());
    }

    private User requireActor() {
        User actor = users.findByEmail(security.getCurrentUserEmail())
                .orElseThrow(() -> new AccessDeniedException("Tài khoản không còn hợp lệ"));
        if (actor.getStatus() != User.UserStatus.ACTIVE
                || (actor.getRole() != User.UserRole.PARTNER && actor.getRole() != User.UserRole.ADMIN)) {
            throw new AccessDeniedException("Bạn không có quyền quản lý loại phòng");
        }
        return actor;
    }

    private void requireOwner(User actor, Partner partner) {
        if (actor.getRole() != User.UserRole.ADMIN && !actor.getId().equals(partner.getUserId())) {
            throw notFound();
        }
    }

    private void requireActivePartner(User actor, Partner partner) {
        if (partner.getStatus() != Partner.PartnerStatus.ACTIVE) {
            if (actor.getRole() == User.UserRole.ADMIN) {
                throw new ResourceConflictException("Partner phải ACTIVE để quản lý loại phòng");
            }
            throw new AccessDeniedException("Hồ sơ Partner phải ACTIVE");
        }
    }

    private ResourceNotFoundException notFound() {
        return new ResourceNotFoundException("Không tìm thấy chỗ nghỉ");
    }
}
