package vn.staynest.feature.rateplan;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockTimeoutException;
import jakarta.persistence.PessimisticLockException;
import jakarta.validation.Validator;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.staynest.dto.ResultPageDTO;
import vn.staynest.exception.*;
import vn.staynest.feature.cancellationpolicy.CancellationPolicy;
import vn.staynest.feature.cancellationpolicy.CancellationPolicyRepository;
import vn.staynest.feature.partner.*;
import vn.staynest.feature.property.*;
import vn.staynest.feature.roomtype.*;
import vn.staynest.feature.user.*;
import vn.staynest.feature.rateplan.dto.*;
import vn.staynest.security.SecurityUtil;

@Service
@PreAuthorize("hasAnyRole('PARTNER', 'ADMIN')")
public class RatePlanServiceImpl implements RatePlanService {
    private final RatePlanRepository plans;
    private final RoomTypeRepository rooms;
    private final PropertyRepository properties;
    private final PartnerRepository partners;
    private final CancellationPolicyRepository policies;
    private final UserRepository users;
    private final SecurityUtil security;
    private final EntityManager entityManager;
    private final Validator validator;

    public RatePlanServiceImpl(RatePlanRepository plans, RoomTypeRepository rooms, PropertyRepository properties,
            PartnerRepository partners, CancellationPolicyRepository policies, UserRepository users,
            SecurityUtil security, EntityManager entityManager, Validator validator) {
        this.plans = plans;
        this.rooms = rooms;
        this.properties = properties;
        this.partners = partners;
        this.policies = policies;
        this.users = users;
        this.security = security;
        this.entityManager = entityManager;
        this.validator = validator;
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public RatePlanResponse create(CreateRatePlanRequest request) {
        User actor = requireActor();
        if (request == null || !validator.validate(request).isEmpty()) {
            throw new InvalidRequestException("Gói giá không hợp lệ");
        }
        try {
            RoomType candidate = rooms.findById(request.roomTypeId()).orElseThrow(this::roomNotFound);
            Property candidateProperty = candidate.getProperty();
            Long propertyId = candidateProperty.getId();
            Long partnerId = candidateProperty.getPartner().getId();
            requireOwner(actor, candidateProperty.getPartner());

                                                                                       
                            
            CancellationPolicy policy = policies.findLockedById(request.cancellationPolicyId())
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chính sách hủy"));
            entityManager.refresh(policy);
            if (policy.getStatus() != CancellationPolicy.PolicyStatus.ACTIVE) {
                throw new ResourceConflictException("Chính sách hủy phải ACTIVE để tạo gói giá");
            }
            Partner partner = partners.findLockedById(partnerId).orElseThrow(this::roomNotFound);
            entityManager.refresh(partner);
            requireOwner(actor, partner);
            requireActivePartner(actor, partner);
            Property property = properties.findLockedById(propertyId).orElseThrow(this::roomNotFound);
            entityManager.refresh(property);
            if (!partnerId.equals(property.getPartner().getId())) {
                throw parentConflict();
            }
            RoomType room = rooms.findLockedById(request.roomTypeId()).orElseThrow(this::roomNotFound);
            entityManager.refresh(room);
            if (!propertyId.equals(room.getProperty().getId())) {
                throw parentConflict();
            }

            RatePlan plan = new RatePlan();
            plan.setRoomType(room);
            plan.setCancellationPolicy(policy);
            plan.setName(request.name().trim());
            plan.setRefundable(request.isRefundable());
            plan.setPriceModifierPercent(request.priceModifierPercent().setScale(2));
            plan.setStatus(request.status());
            return RatePlanResponse.fromEntity(plans.saveAndFlush(plan));
        } catch (PessimisticLockingFailureException | PessimisticLockException | LockTimeoutException ex) {
            throw new ResourceConflictException("Danh mục đang được xử lý, vui lòng thử lại", ex);
        } catch (DataIntegrityViolationException ex) {
            throw new ResourceConflictException("Không thể tạo gói giá với dữ liệu hiện tại, hãy tải lại danh mục", ex);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public ResultPageDTO<RatePlanResponse> listMine(Long roomTypeId, int page, int size) {
        User actor = requireActor();
        if (roomTypeId == null || roomTypeId <= 0 || page < 0 || size < 1 || size > 50) {
            throw new InvalidRequestException("roomTypeId phải dương; page >= 0; size từ 1 đến 50");
        }
        RoomType room = rooms.findById(roomTypeId).orElseThrow(this::roomNotFound);
        Partner partner = room.getProperty().getPartner();
        requireOwner(actor, partner);
        if (actor.getRole() != User.UserRole.ADMIN) {
            requireActivePartner(actor, partner);
        }
        var result = plans.findAllByRoomType_Id(roomTypeId,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id")));
        return ResultPageDTO.of(result.getContent().stream().map(RatePlanResponse::fromEntity).toList(),
                result.getNumber(), result.getSize(), result.getTotalElements());
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public RatePlanResponse update(Long id, UpdateRatePlanRequest request) {
        User actor = requireActor();
        if (request == null || !validator.validate(request).isEmpty()) {
            throw new InvalidRequestException("Gói giá không hợp lệ");
        }
        return mutate(actor, id, request.cancellationPolicyId(), (plan, selectedPolicy) -> {
            boolean deactivatingExistingPolicy = request.status() == RatePlan.RateStatus.INACTIVE
                    && selectedPolicy.getId().equals(plan.getCancellationPolicy().getId());
            if (selectedPolicy.getStatus() != CancellationPolicy.PolicyStatus.ACTIVE && !deactivatingExistingPolicy) {
                throw new ResourceConflictException("Chính sách hủy phải ACTIVE khi chọn mới hoặc mở gói giá");
            }
            plan.setCancellationPolicy(selectedPolicy);
            plan.setName(request.name().trim());
            plan.setRefundable(request.isRefundable());
            plan.setPriceModifierPercent(request.priceModifierPercent().setScale(2));
            plan.setStatus(request.status());
            plans.flush();
            return RatePlanResponse.fromEntity(plan);
        });
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void delete(Long id) {
        mutate(requireActor(), id, null, (plan, policy) -> {
            if (plan.getStatus() != RatePlan.RateStatus.INACTIVE) {
                throw new ResourceConflictException("Hãy chuyển gói giá sang INACTIVE trước khi xóa");
            }
            plans.delete(plan);
            plans.flush();
            return null;
        });
    }

    private <T> T mutate(User actor, Long id, Long selectedPolicyId,
            java.util.function.BiFunction<RatePlan, CancellationPolicy, T> operation) {
        if (id == null || id <= 0) {
            throw new InvalidRequestException("id phải là số dương");
        }
        try {
            RatePlan candidate = plans.findById(id).orElseThrow(this::planNotFound);
            RoomType candidateRoom = candidate.getRoomType();
            Long roomId = candidateRoom.getId();
            Long propertyId = candidateRoom.getProperty().getId();
            Long partnerId = candidateRoom.getProperty().getPartner().getId();
            Long oldPolicyId = candidate.getCancellationPolicy().getId();
            requirePlanOwner(actor, candidateRoom.getProperty().getPartner());
            Long targetPolicyId = selectedPolicyId == null ? oldPolicyId : selectedPolicyId;
                                                                                        
            var policyIds = new java.util.TreeSet<>(java.util.List.of(oldPolicyId, targetPolicyId));
            var lockedPolicies = new java.util.HashMap<Long, CancellationPolicy>();
            for (Long policyId : policyIds) {
                CancellationPolicy policy = policies.findLockedById(policyId)
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chính sách hủy"));
                entityManager.refresh(policy);
                lockedPolicies.put(policyId, policy);
            }
            Partner partner = partners.findLockedById(partnerId).orElseThrow(this::planNotFound);
            entityManager.refresh(partner);
            requirePlanOwner(actor, partner);
            requireActivePartner(actor, partner);
            Property property = properties.findLockedById(propertyId).orElseThrow(this::planNotFound);
            entityManager.refresh(property);
            if (!partnerId.equals(property.getPartner().getId())) {
                throw parentConflict();
            }
            RoomType room = rooms.findLockedById(roomId).orElseThrow(this::planNotFound);
            entityManager.refresh(room);
            if (!propertyId.equals(room.getProperty().getId())) {
                throw parentConflict();
            }
            RatePlan plan = plans.findLockedById(id).orElseThrow(this::planNotFound);
            entityManager.refresh(plan);
            if (!roomId.equals(plan.getRoomType().getId())
                    || !oldPolicyId.equals(plan.getCancellationPolicy().getId())) {
                throw new ResourceConflictException("Gói giá đã đổi quan hệ trong lúc chờ, hãy tải lại và thử tiếp");
            }
            return operation.apply(plan, lockedPolicies.get(targetPolicyId));
        } catch (PessimisticLockingFailureException | PessimisticLockException | LockTimeoutException ex) {
            throw new ResourceConflictException("Gói giá đang được xử lý, vui lòng thử lại", ex);
        } catch (DataIntegrityViolationException ex) {
            throw new ResourceConflictException(
                    "Gói giá đang được tham chiếu hoặc dữ liệu xung đột, không thể thay đổi", ex);
        }
    }

    private ResourceNotFoundException planNotFound() {
        return new ResourceNotFoundException("Không tìm thấy gói giá");
    }

    private void requirePlanOwner(User actor, Partner partner) {
        if (actor.getRole() != User.UserRole.ADMIN && !actor.getId().equals(partner.getUserId())) {
            throw planNotFound();
        }
    }

    private User requireActor() {
        User actor = users.findByEmail(security.getCurrentUserEmail())
                .orElseThrow(() -> new AccessDeniedException("Tài khoản không còn hợp lệ"));
        if (actor.getStatus() != User.UserStatus.ACTIVE
                || (actor.getRole() != User.UserRole.PARTNER && actor.getRole() != User.UserRole.ADMIN)) {
            throw new AccessDeniedException("Bạn không có quyền quản lý gói giá");
        }
        return actor;
    }

    private void requireOwner(User actor, Partner partner) {
        if (actor.getRole() != User.UserRole.ADMIN && !actor.getId().equals(partner.getUserId())) {
            throw roomNotFound();
        }
    }

    private void requireActivePartner(User actor, Partner partner) {
        if (partner.getStatus() != Partner.PartnerStatus.ACTIVE) {
            if (actor.getRole() == User.UserRole.ADMIN) {
                throw new ResourceConflictException("Partner phải ACTIVE để quản lý gói giá");
            }
            throw new AccessDeniedException("Hồ sơ Partner phải ACTIVE");
        }
    }

    private ResourceNotFoundException roomNotFound() {
        return new ResourceNotFoundException("Không tìm thấy loại phòng");
    }

    private ResourceConflictException parentConflict() {
        return new ResourceConflictException("Quan hệ danh mục đã thay đổi, hãy thử lại");
    }
}
