package vn.staynest.feature.cancellationpolicy;

import java.util.function.Function;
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
import vn.staynest.feature.cancellationpolicy.dto.*;
import vn.staynest.feature.user.User;
import vn.staynest.feature.user.UserRepository;
import vn.staynest.security.SecurityUtil;

@Service
@PreAuthorize("hasRole('ADMIN')")
public class CancellationPolicyServiceImpl implements CancellationPolicyService {
    private final CancellationPolicyRepository policies;
    private final UserRepository users;
    private final SecurityUtil security;
    private final EntityManager entityManager;
    private final Validator validator;

    public CancellationPolicyServiceImpl(CancellationPolicyRepository policies, UserRepository users,
            SecurityUtil security, EntityManager entityManager, Validator validator) {
        this.policies = policies;
        this.users = users;
        this.security = security;
        this.entityManager = entityManager;
        this.validator = validator;
    }

    @Override
    @Transactional
    public CancellationPolicyResponse create(CreateCancellationPolicyRequest request) {
        requireAdmin();
        validate(request);
        CancellationPolicy policy = new CancellationPolicy();
        policy.setName(request.name().trim());
        policy.setFreeCancelBeforeHours(request.freeCancelBeforeHours());
        policy.setPenaltyPercent(request.penaltyPercent().setScale(2));
        policy.setStatus(request.status());
        try {
            return CancellationPolicyResponse.fromEntity(policies.saveAndFlush(policy));
        } catch (DataIntegrityViolationException ex) {
            throw conflict(ex);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public ResultPageDTO<CancellationPolicyResponse> list(int page, int size, CancellationPolicy.PolicyStatus status) {
        requireAdmin();
        if (page < 0 || size < 1 || size > 50) {
            throw new InvalidRequestException("page >= 0; size từ 1 đến 50");
        }
        var pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id"));
        var result = status == null ? policies.findAll(pageable) : policies.findAllByStatus(status, pageable);
        return ResultPageDTO.of(result.getContent().stream().map(CancellationPolicyResponse::fromEntity).toList(),
                result.getNumber(), result.getSize(), result.getTotalElements());
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public CancellationPolicyResponse update(Long id, UpdateCancellationPolicyRequest request) {
        requireAdmin();
        validate(request);
        return mutate(id, policy -> {
            policy.setName(request.name().trim());
            policy.setFreeCancelBeforeHours(request.freeCancelBeforeHours());
            policy.setPenaltyPercent(request.penaltyPercent().setScale(2));
            policy.setStatus(request.status());
            policies.flush();
            return CancellationPolicyResponse.fromEntity(policy);
        });
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void delete(Long id) {
        requireAdmin();
        mutate(id, policy -> {
            if (policy.getStatus() != CancellationPolicy.PolicyStatus.INACTIVE) {
                throw new ResourceConflictException("Hãy chuyển chính sách sang INACTIVE trước khi xóa");
            }
            policies.delete(policy);
            policies.flush();
            return null;
        });
    }

    private <T> T mutate(Long id, Function<CancellationPolicy, T> operation) {
        if (id == null || id <= 0) {
            throw new InvalidRequestException("id phải là số dương");
        }
        try {
            var policy = policies.findLockedById(id)
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chính sách hủy"));
            entityManager.refresh(policy);
            return operation.apply(policy);
        } catch (PessimisticLockingFailureException | PessimisticLockException | LockTimeoutException ex) {
            throw new ResourceConflictException("Chính sách đang được xử lý, vui lòng thử lại", ex);
        } catch (DataIntegrityViolationException ex) {
            throw conflict(ex);
        }
    }

    private void requireAdmin() {
        User actor = users.findByEmail(security.getCurrentUserEmail())
                .orElseThrow(() -> new AccessDeniedException("Tài khoản quản trị không còn hợp lệ"));
        if (actor.getRole() != User.UserRole.ADMIN || actor.getStatus() != User.UserStatus.ACTIVE) {
            throw new AccessDeniedException("Bạn không có quyền quản lý chính sách hủy");
        }
    }

    private void validate(Object request) {
        if (request == null || !validator.validate(request).isEmpty()) {
            throw new InvalidRequestException("Chính sách hủy không hợp lệ");
        }
    }

    private ResourceConflictException conflict(Exception ex) {
        return new ResourceConflictException(
                "Chính sách đang được tham chiếu hoặc dữ liệu xung đột, không thể thay đổi", ex);
    }
}
