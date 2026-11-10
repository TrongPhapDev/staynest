package vn.staynest.feature.cancellationpolicy;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import jakarta.persistence.EntityManager;
import jakarta.validation.Validation;
import org.junit.jupiter.api.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.data.domain.*;
import org.springframework.security.access.AccessDeniedException;
import vn.staynest.exception.*;
import vn.staynest.feature.cancellationpolicy.dto.*;
import vn.staynest.feature.user.*;
import vn.staynest.security.SecurityUtil;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CancellationPolicyServiceImplTest {
    static final jakarta.validation.ValidatorFactory FACTORY = Validation.buildDefaultValidatorFactory();
    CancellationPolicyRepository policies;
    UserRepository users;
    SecurityUtil security;
    EntityManager em;
    CancellationPolicyService service;
    User admin;
    CancellationPolicy policy;

    @AfterAll
    static void closeValidation() {
        FACTORY.close();
    }

    @BeforeEach
    void setup() {
        policies = mock(CancellationPolicyRepository.class);
        users = mock(UserRepository.class);
        security = mock(SecurityUtil.class);
        em = mock(EntityManager.class);
        service = new CancellationPolicyService(policies, users, security, em, FACTORY.getValidator());
        admin = new User();
        admin.setId(1L);
        admin.setRole(User.UserRole.ADMIN);
        admin.setStatus(User.UserStatus.ACTIVE);
        when(security.getCurrentUserEmail()).thenReturn("admin@example.com");
        when(users.findByEmail("admin@example.com")).thenReturn(Optional.of(admin));
        policy = new CancellationPolicy();
        policy.setId(11L);
        policy.setName("Old");
        policy.setFreeCancelBeforeHours(24);
        policy.setPenaltyPercent(new BigDecimal("50.00"));
        policy.setStatus(CancellationPolicy.PolicyStatus.INACTIVE);
        when(policies.findLockedById(11L)).thenReturn(Optional.of(policy));
        when(policies.saveAndFlush(any())).thenAnswer(call -> {
            CancellationPolicy p = call.getArgument(0);
            p.setId(12L);
            p.onCreate();
            return p;
        });
    }

    CreateCancellationPolicyRequest create() {
        return new CreateCancellationPolicyRequest(" Flexible ", 24, new BigDecimal("50"),
                CancellationPolicy.PolicyStatus.ACTIVE);
    }

    UpdateCancellationPolicyRequest update() {
        return new UpdateCancellationPolicyRequest(" Revised ", 48, new BigDecimal("12.50"),
                CancellationPolicy.PolicyStatus.ACTIVE);
    }

    @Test
    void adminCreateTrimsAndNormalizesPercentageWithoutChangingUser() {
        var result = service.create(create());
        assertEquals(12L, result.id());
        assertEquals("Flexible", result.name());
        assertEquals(24, result.freeCancelBeforeHours());
        assertEquals(new BigDecimal("50.00"), result.penaltyPercent());
        assertEquals("ACTIVE", result.status());
        assertNotNull(result.createdAt());
        assertEquals(result.createdAt(), result.updatedAt());
        verify(users, never()).save(any());
    }

    @Test
    void boundaryZeroAndHundredAreValid() {
        for (String percent : List.of("0", "100")) {
            var result = service.create(new CreateCancellationPolicyRequest("No free window", 0,
                    new BigDecimal(percent), CancellationPolicy.PolicyStatus.INACTIVE));
            assertEquals(0, result.freeCancelBeforeHours());
            assertEquals(new BigDecimal(percent).setScale(2), result.penaltyPercent());
        }
    }

    @Test
    void invalidCreateCannotReachRepository() {
        var bad = List.of(
                new CreateCancellationPolicyRequest(" ", 24, BigDecimal.ZERO, CancellationPolicy.PolicyStatus.ACTIVE),
                new CreateCancellationPolicyRequest("x".repeat(151), 24, BigDecimal.ZERO,
                        CancellationPolicy.PolicyStatus.ACTIVE),
                new CreateCancellationPolicyRequest("Policy", null, BigDecimal.ZERO,
                        CancellationPolicy.PolicyStatus.ACTIVE),
                new CreateCancellationPolicyRequest("Policy", -1, BigDecimal.ZERO,
                        CancellationPolicy.PolicyStatus.ACTIVE),
                new CreateCancellationPolicyRequest("Policy", 24, null, CancellationPolicy.PolicyStatus.ACTIVE),
                new CreateCancellationPolicyRequest("Policy", 24, new BigDecimal("-0.01"),
                        CancellationPolicy.PolicyStatus.ACTIVE),
                new CreateCancellationPolicyRequest("Policy", 24, new BigDecimal("100.01"),
                        CancellationPolicy.PolicyStatus.ACTIVE),
                new CreateCancellationPolicyRequest("Policy", 24, new BigDecimal("12.345"),
                        CancellationPolicy.PolicyStatus.ACTIVE),
                new CreateCancellationPolicyRequest("Policy", 24, BigDecimal.ZERO, null));
        for (var input : bad) {
            assertThrows(InvalidRequestException.class, () -> service.create(input));
        }
        assertThrows(InvalidRequestException.class, () -> service.create(null));
        verifyNoInteractions(policies);
    }

    @Test
    void updateLocksRefreshesThenMapsFullForm() {
        var result = service.update(11L, update());
        assertEquals("Revised", result.name());
        assertEquals(48, result.freeCancelBeforeHours());
        assertEquals(new BigDecimal("12.50"), result.penaltyPercent());
        assertEquals("ACTIVE", result.status());
        var order = inOrder(policies, em);
        order.verify(policies).findLockedById(11L);
        order.verify(em).refresh(policy);
        order.verify(policies).flush();
        verify(policies, never()).save(any());
    }

    @Test
    void invalidUpdateDoesNotLockOrChangePolicy() {
        assertThrows(InvalidRequestException.class,
                () -> service.update(11L, new UpdateCancellationPolicyRequest(" ", null, new BigDecimal("101"), null)));
        assertThrows(InvalidRequestException.class, () -> service.update(11L, null));
        assertEquals("Old", policy.getName());
        verifyNoInteractions(policies, em);
    }

    @Test
    void deleteInactiveFlushesOnlyPolicy() {
        service.delete(11L);
        var order = inOrder(policies, em);
        order.verify(policies).findLockedById(11L);
        order.verify(em).refresh(policy);
        order.verify(policies).delete(policy);
        order.verify(policies).flush();
        verify(users, never()).delete(any(vn.staynest.feature.user.User.class));
    }

    @Test
    void activeDeleteIsConflict() {
        policy.setStatus(CancellationPolicy.PolicyStatus.ACTIVE);
        assertThrows(ResourceConflictException.class, () -> service.delete(11L));
        verify(policies, never()).delete(any());
    }

    @Test
    void refreshedStateWinsBeforeDeleteGuard() {
        doAnswer(call -> {
            policy.setStatus(CancellationPolicy.PolicyStatus.ACTIVE);
            return null;
        }).when(em).refresh(policy);
        assertThrows(ResourceConflictException.class, () -> service.delete(11L));
        verify(policies, never()).delete(any());
    }

    @Test
    void fkFailureAtFlushIsSafeConflict() {
        doThrow(new DataIntegrityViolationException("secret SQL")).when(policies).flush();
        var ex = assertThrows(ResourceConflictException.class, () -> service.delete(11L));
        assertFalse(ex.getMessage().contains("secret"));
    }

    @Test
    void createIntegrityFailureDoesNotReturnSuccess() {
        doThrow(new DataIntegrityViolationException("secret SQL")).when(policies).saveAndFlush(any());
        var ex = assertThrows(ResourceConflictException.class, () -> service.create(create()));
        assertFalse(ex.getMessage().contains("secret"));
    }

    @Test
    void lockFailureIsSafeRetryableConflict() {
        when(policies.findLockedById(11L)).thenThrow(new PessimisticLockingFailureException("secret SQL"));
        var ex = assertThrows(ResourceConflictException.class, () -> service.update(11L, update()));
        assertFalse(ex.getMessage().contains("secret"));
        verify(policies, never()).flush();
    }

    @Test
    void missingPolicyAndInvalidIdAreDistinctErrors() {
        when(policies.findLockedById(11L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.delete(11L));
        assertThrows(InvalidRequestException.class, () -> service.delete(0L));
        assertThrows(InvalidRequestException.class, () -> service.update(null, update()));
    }

    @Test
    void lockedDemotedOrMissingAdminIsDeniedBeforeDataAccess() {
        admin.setStatus(User.UserStatus.LOCKED);
        assertThrows(AccessDeniedException.class, () -> service.create(create()));
        admin.setStatus(User.UserStatus.ACTIVE);
        admin.setRole(User.UserRole.PARTNER);
        assertThrows(AccessDeniedException.class, () -> service.delete(11L));
        when(users.findByEmail(any())).thenReturn(Optional.empty());
        assertThrows(AccessDeniedException.class, () -> service.list(0, 10, null));
        verifyNoInteractions(policies);
    }

    @Test
    void adminListIncludesBothStatesWithPaginationWithoutLocks() {
        var pageable = PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "id"));
        CancellationPolicy active = new CancellationPolicy();
        active.setId(12L);
        active.setName("Active");
        active.setStatus(CancellationPolicy.PolicyStatus.ACTIVE);
        active.setPenaltyPercent(BigDecimal.ZERO);
        when(policies.findAll(pageable)).thenReturn(new PageImpl<>(List.of(active, policy), pageable, 2));
        var result = service.list(0, 10, null);
        assertEquals(List.of("ACTIVE", "INACTIVE"),
                result.content().stream().map(CancellationPolicyResponse::status).toList());
        assertEquals(2, result.meta().totalElements());
        verifyNoInteractions(em);
        verify(policies, never()).findLockedById(any());
    }

    @Test
    void adminListOptionalStatusIsAppliedInQuery() {
        var pageable = PageRequest.of(1, 2, Sort.by(Sort.Direction.DESC, "id"));
        when(policies.findAllByStatus(CancellationPolicy.PolicyStatus.INACTIVE, pageable))
                .thenReturn(new PageImpl<>(List.of(policy), pageable, 3));
        assertEquals(3, service.list(1, 2, CancellationPolicy.PolicyStatus.INACTIVE).meta().totalElements());
        verify(policies, never()).findAll(any(Pageable.class));
    }

    @Test
    void invalidPaginationDoesNotQuery() {
        assertThrows(InvalidRequestException.class, () -> service.list(-1, 10, null));
        assertThrows(InvalidRequestException.class, () -> service.list(0, 0, null));
        assertThrows(InvalidRequestException.class, () -> service.list(0, 51, null));
        verifyNoInteractions(policies);
    }
}
