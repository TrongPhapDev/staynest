package vn.staynest.feature.property;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import vn.staynest.exception.InvalidRequestException;
import vn.staynest.exception.ResourceConflictException;
import vn.staynest.exception.ResourceNotFoundException;
import vn.staynest.feature.partner.Partner;
import vn.staynest.feature.partner.PartnerRepository;
import vn.staynest.feature.property.dto.CreatePropertyRequest;
import vn.staynest.feature.user.User;
import vn.staynest.feature.user.UserRepository;
import vn.staynest.security.SecurityUtil;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

// Pure decisions/propagation; no transaction proxy, SQL lock or DB rollback proof.
@ExtendWith(MockitoExtension.class)
class PropertyServiceImplTest {
    @Mock PropertyRepository properties;
    @Mock PartnerRepository partners;
    @Mock UserRepository users;
    @Mock SecurityUtil security;
    @Mock EntityManager entityManager;
    PropertyServiceImpl service;

    @BeforeEach void setup() { service = new PropertyServiceImpl(properties, partners, users, security, entityManager); }

    User user(long id, User.UserRole role, User.UserStatus status) {
        User u = new User(); u.setId(id); u.setRole(role); u.setStatus(status); return u;
    }
    void actor(User.UserRole role) {
        when(security.getCurrentUserEmail()).thenReturn("actor@example.com");
        when(users.findByEmail("actor@example.com"))
            .thenReturn(Optional.of(user(100L, role, User.UserStatus.ACTIVE)));
    }
    Partner partner(long ownerId) {
        Partner p = new Partner(); p.setId(7L); p.setUserId(ownerId); p.setStatus(Partner.PartnerStatus.ACTIVE); return p;
    }
    Partner partnerActor() {
        actor(User.UserRole.PARTNER);
        when(users.findById(100L)).thenReturn(Optional.of(user(100L, User.UserRole.PARTNER, User.UserStatus.ACTIVE)));
        Partner p = partner(100L);
        when(partners.findLockedByUserId(100L)).thenReturn(Optional.of(p));
        return p;
    }
    Partner adminCandidate(User owner) {
        actor(User.UserRole.ADMIN);
        Partner p = partner(2L);
        when(partners.findById(7L)).thenReturn(Optional.of(p));
        when(users.findById(2L)).thenReturn(Optional.of(owner));
        return p;
    }
    void saved() {
        when(properties.saveAndFlush(any(Property.class))).thenAnswer(call -> {
            Property p = call.getArgument(0);
            p.setId(19L);
            p.setCreatedAt(Instant.parse("2026-10-24T00:00:00Z"));
            p.setUpdatedAt(p.getCreatedAt());
            return p;
        });
    }
    CreatePropertyRequest request(Long id) {
        return new CreatePropertyRequest(id, " StayNest ", Property.PropertyType.HOMESTAY, null,
            " Da Lat ", " 12 Example ", new BigDecimal("11.9404192"), new BigDecimal("108.4583132"), " Description ");
    }

    @Test void partnerCreatesForOwnProfilePendingAndTrimsText() {
        Partner owner = partnerActor(); saved();
        var result = service.create(request(null));
        assertEquals(19L, result.id()); assertEquals(7L, result.partnerId());
        assertEquals("PENDING", result.status()); assertEquals("StayNest", result.name());
        assertEquals("Da Lat", result.city()); assertEquals("12 Example", result.address());
        assertEquals("Description", result.description());
        assertEquals(new BigDecimal("108.4583132"), result.longitude());
        assertEquals(Partner.PartnerStatus.ACTIVE, owner.getStatus());
        verify(users, never()).save(any());
    }

    @Test void adminUsesSelectedPartnerAndLocksUserBeforePartner() {
        User owner = user(2L, User.UserRole.PARTNER, User.UserStatus.ACTIVE);
        Partner p = adminCandidate(owner);
        when(partners.findLockedById(7L)).thenReturn(Optional.of(p)); saved();
        assertEquals(7L, service.create(request(7L)).partnerId());
        var order = inOrder(users, partners);
        order.verify(users).findById(2L);
        order.verify(partners).findLockedById(7L);
        assertEquals(User.UserRole.PARTNER, owner.getRole());
        verify(users, never()).save(any());
    }

    @Test void partnerCannotSpecifyOwnerEvenOwnId() {
        actor(User.UserRole.PARTNER);
        assertThrows(InvalidRequestException.class, () -> service.create(request(7L)));
        verifyNoInteractions(properties, partners);
    }

    @Test void adminMustSpecifyOwner() {
        actor(User.UserRole.ADMIN);
        assertThrows(InvalidRequestException.class, () -> service.create(request(null)));
        verifyNoInteractions(properties, partners);
    }

    @Test void adminMissingPartnerIs404() {
        actor(User.UserRole.ADMIN);
        when(partners.findById(999L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.create(request(999L)));
        verifyNoInteractions(properties);
    }

    @Test void partnerWithoutProfileIs404() {
        actor(User.UserRole.PARTNER);
        when(users.findById(100L)).thenReturn(Optional.of(user(100L, User.UserRole.PARTNER, User.UserStatus.ACTIVE)));
        when(partners.findLockedByUserId(100L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.create(request(null)));
        verifyNoInteractions(properties);
    }

    @Test void partnerPendingOrSuspendedCannotCreate() {
        Partner p = partnerActor();
        for (var status : List.of(Partner.PartnerStatus.PENDING, Partner.PartnerStatus.SUSPENDED)) {
            p.setStatus(status);
            assertThrows(AccessDeniedException.class, () -> service.create(request(null)));
        }
        verifyNoInteractions(properties);
    }

    @Test void adminTargetPartnerSuspendedIs409() {
        Partner p = adminCandidate(user(2L, User.UserRole.PARTNER, User.UserStatus.ACTIVE));
        p.setStatus(Partner.PartnerStatus.SUSPENDED);
        when(partners.findLockedById(7L)).thenReturn(Optional.of(p));
        assertThrows(ResourceConflictException.class, () -> service.create(request(7L)));
        verifyNoInteractions(properties);
    }

    @Test void adminOwnerUserLockedOrWrongRoleIs409() {
        User owner = user(2L, User.UserRole.PARTNER, User.UserStatus.LOCKED);
        adminCandidate(owner);
        assertThrows(ResourceConflictException.class, () -> service.create(request(7L)));
        owner.setStatus(User.UserStatus.ACTIVE); owner.setRole(User.UserRole.ADMIN);
        assertThrows(ResourceConflictException.class, () -> service.create(request(7L)));
        verify(partners, never()).findLockedById(anyLong());
        verifyNoInteractions(properties);
    }

    @Test void staleGuestRoleOrLockedActorIs403() {
        actor(User.UserRole.GUEST);
        assertThrows(AccessDeniedException.class, () -> service.create(request(null)));
        when(users.findByEmail("actor@example.com"))
            .thenReturn(Optional.of(user(100L, User.UserRole.ADMIN, User.UserStatus.LOCKED)));
        assertThrows(AccessDeniedException.class, () -> service.create(request(7L)));
        verifyNoInteractions(properties, partners);
    }

    @Test void deletedActorIs403() {
        when(security.getCurrentUserEmail()).thenReturn("actor@example.com");
        when(users.findByEmail("actor@example.com")).thenReturn(Optional.empty());
        assertThrows(AccessDeniedException.class, () -> service.create(request(null)));
        verifyNoInteractions(properties, partners);
    }

    @Test void partnerUserLockedAfterActorReadIs403() {
        actor(User.UserRole.PARTNER);
        when(users.findById(100L)).thenReturn(Optional.of(user(100L, User.UserRole.PARTNER, User.UserStatus.LOCKED)));
        assertThrows(AccessDeniedException.class, () -> service.create(request(null)));
        verifyNoInteractions(properties, partners);
    }

    @Test void partnerDisappearingBeforeLockIs404() {
        adminCandidate(user(2L, User.UserRole.PARTNER, User.UserStatus.ACTIVE));
        when(partners.findLockedById(7L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.create(request(7L)));
        verifyNoInteractions(properties);
    }

    @Test void changedOwnerIsConflict() {
        adminCandidate(user(2L, User.UserRole.PARTNER, User.UserStatus.ACTIVE));
        when(partners.findLockedById(7L)).thenReturn(Optional.of(partner(999L)));
        assertThrows(ResourceConflictException.class, () -> service.create(request(7L)));
        verifyNoInteractions(properties);
    }

    @Test void writeFailurePropagatesForRollback() {
        partnerActor();
        when(properties.saveAndFlush(any())).thenThrow(new IllegalStateException("simulated insert failure"));
        assertThrows(IllegalStateException.class, () -> service.create(request(null)));
        verify(users, never()).save(any());
    }

    @Test void refreshedPartnerStatusIsCheckedBeforeInsert() {
        Partner p = partnerActor();
        doAnswer(call -> {
            if (call.getArgument(0) == p) { p.setStatus(Partner.PartnerStatus.SUSPENDED); }
            return null;
        }).when(entityManager).refresh(any());
        assertThrows(AccessDeniedException.class, () -> service.create(request(null)));
        verifyNoInteractions(properties);
    }

    @Test void refreshedOwnerStatusIsCheckedBeforePartnerLookup() {
        actor(User.UserRole.PARTNER);
        User owner = user(100L, User.UserRole.PARTNER, User.UserStatus.ACTIVE);
        when(users.findById(100L)).thenReturn(Optional.of(owner));
        doAnswer(call -> { owner.setStatus(User.UserStatus.LOCKED); return null; })
            .when(entityManager).refresh(owner);
        assertThrows(AccessDeniedException.class, () -> service.create(request(null)));
        verifyNoInteractions(properties, partners);
    }

    // Small Spring context with mocks only: proves discovery/injection, not DB transactions.
    @Test void componentScanRegistersServiceForControllerInjection() {
        try (var context = new AnnotationConfigApplicationContext()) {
            context.registerBean(PropertyRepository.class, () -> properties);
            context.registerBean(PartnerRepository.class, () -> partners);
            context.registerBean(UserRepository.class, () -> users);
            context.registerBean(SecurityUtil.class, () -> security);
            context.registerBean(EntityManager.class, () -> entityManager);
            context.registerBean(jakarta.validation.Validator.class,
                    () -> mock(jakarta.validation.Validator.class));
            context.scan("vn.staynest.feature.property");
            context.refresh();
            assertTrue(context.containsBean("propertyServiceImpl"),
                    "PropertyServiceImpl is not discovered by Spring; add @Service to the implementation");
            assertInstanceOf(PropertyServiceImpl.class, context.getBean(PropertyService.class));
        }
    }
}
