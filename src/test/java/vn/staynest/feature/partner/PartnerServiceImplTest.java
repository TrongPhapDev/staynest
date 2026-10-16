package vn.staynest.feature.partner;

import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import vn.staynest.exception.DuplicateResourceException;
import vn.staynest.exception.ResourceNotFoundException;
import vn.staynest.feature.partner.dto.CreatePartnerRequest;
import vn.staynest.feature.user.User;
import vn.staynest.feature.user.UserRepository;
import vn.staynest.security.SecurityUtil;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PartnerServiceImplTest {
    @Mock PartnerRepository partnerRepository;
    @Mock UserRepository userRepository;
    @Mock SecurityUtil securityUtil;
    PartnerServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new PartnerServiceImpl(partnerRepository, userRepository, securityUtil);
    }

    User user(long id, User.UserRole role, User.UserStatus status) {
        var user = new User();
        user.setId(id);
        user.setRole(role);
        user.setStatus(status);
        return user;
    }

    void actor(User actor) {
        when(securityUtil.getCurrentUserEmail()).thenReturn("admin@example.com");
        when(userRepository.findByEmail("admin@example.com")).thenReturn(Optional.of(actor));
    }

    void admin() {
        actor(user(100L, User.UserRole.ADMIN, User.UserStatus.ACTIVE));
    }

    User guestTarget() {
        var target = user(2L, User.UserRole.GUEST, User.UserStatus.ACTIVE);
        when(userRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(target));
        return target;
    }

    void savedPartner() {
        when(partnerRepository.saveAndFlush(any(Partner.class))).thenAnswer(invocation -> {
            Partner partner = invocation.getArgument(0);
            partner.setId(7L);
            // Fixtures only; no claim of actual JPA lifecycle/DB behavior.
            partner.setCreatedAt(Instant.parse("2026-10-16T00:00:00Z"));
            partner.setUpdatedAt(partner.getCreatedAt());
            return partner;
        });
    }

    @Test
    void create_valid_createsPendingAndPromotesTarget() {
        admin();
        var target = guestTarget();
        savedPartner();

        var result = service.create(new CreatePartnerRequest(2L, "  StayNest  "));

        assertEquals(7L, result.id());
        assertEquals(2L, result.userId());
        assertEquals("StayNest", result.companyName());
        assertEquals("PENDING", result.status());
        assertEquals(User.UserRole.PARTNER, target.getRole());
        var order = inOrder(userRepository, partnerRepository);
        order.verify(userRepository).findByEmail("admin@example.com");
        order.verify(userRepository).findByIdForUpdate(2L);
        order.verify(partnerRepository).existsByUserId(2L);
        order.verify(partnerRepository).saveAndFlush(any(Partner.class));
        order.verify(userRepository).save(target);
    }

    @Test
    void create_missingTarget_doesNotWrite() {
        admin();
        when(userRepository.findByIdForUpdate(999L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class,
                () -> service.create(new CreatePartnerRequest(999L, "StayNest")));
        verifyNoInteractions(partnerRepository);
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void create_existingPartner_doesNotChangeRole() {
        admin();
        var target = guestTarget();
        when(partnerRepository.existsByUserId(2L)).thenReturn(true);
        assertThrows(DuplicateResourceException.class,
                () -> service.create(new CreatePartnerRequest(2L, "StayNest")));
        assertEquals(User.UserRole.GUEST, target.getRole());
        verify(partnerRepository, never()).saveAndFlush(any(Partner.class));
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void create_actorRoleRemoved_rejectsBeforeTarget() {
        actor(user(100L, User.UserRole.GUEST, User.UserStatus.ACTIVE));
        assertThrows(AccessDeniedException.class,
                () -> service.create(new CreatePartnerRequest(2L, "StayNest")));
        verify(userRepository, never()).findByIdForUpdate(any());
        verifyNoInteractions(partnerRepository);
    }

    @Test
    void create_actorLocked_rejectsBeforeTarget() {
        actor(user(100L, User.UserRole.ADMIN, User.UserStatus.LOCKED));
        assertThrows(AccessDeniedException.class,
                () -> service.create(new CreatePartnerRequest(2L, "StayNest")));
        verify(userRepository, never()).findByIdForUpdate(any());
        verifyNoInteractions(partnerRepository);
    }

    @Test
    void create_adminTarget_doesNotDowngradeAdmin() {
        admin();
        var target = user(2L, User.UserRole.ADMIN, User.UserStatus.ACTIVE);
        when(userRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(target));
        assertThrows(AccessDeniedException.class,
                () -> service.create(new CreatePartnerRequest(2L, "StayNest")));
        assertEquals(User.UserRole.ADMIN, target.getRole());
        verify(partnerRepository, never()).saveAndFlush(any(Partner.class));
    }

    @Test
    void create_lockedTarget_doesNotWrite() {
        admin();
        var target = user(2L, User.UserRole.GUEST, User.UserStatus.LOCKED);
        when(userRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(target));
        assertThrows(AccessDeniedException.class,
                () -> service.create(new CreatePartnerRequest(2L, "StayNest")));
        verify(partnerRepository, never()).saveAndFlush(any(Partner.class));
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void create_roleSaveFails_propagatesFailure() {
        admin();
        var target = guestTarget();
        savedPartner();
        when(userRepository.save(target)).thenThrow(new IllegalStateException("simulated write failure"));
        assertThrows(IllegalStateException.class,
                () -> service.create(new CreatePartnerRequest(2L, "StayNest")));
        // This checks propagation only. A mock cannot prove DB rollback.
    }

    @Test
    void create_actorDeleted_rejectsBeforeTarget() {
        when(securityUtil.getCurrentUserEmail()).thenReturn("admin@example.com");
        when(userRepository.findByEmail("admin@example.com")).thenReturn(Optional.empty());
        assertThrows(AccessDeniedException.class,
                () -> service.create(new CreatePartnerRequest(2L, "StayNest")));
        verify(userRepository, never()).findByIdForUpdate(any());
        verifyNoInteractions(partnerRepository);
    }
}
