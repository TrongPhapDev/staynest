package vn.staynest.feature.partner;

import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import vn.staynest.exception.InvalidRequestException;
import vn.staynest.exception.ResourceNotFoundException;
import vn.staynest.feature.partner.dto.UpdatePartnerRequest;
import vn.staynest.feature.user.User;
import vn.staynest.feature.user.UserRepository;
import vn.staynest.security.SecurityUtil;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

// Service decision tests on production code; no Spring proxy, database, locking or commit evidence.
@ExtendWith(MockitoExtension.class)
class PartnerAdminServiceTest {
    @Mock PartnerRepository partners;
    @Mock UserRepository users;
    @Mock SecurityUtil security;
    PartnerServiceImpl service;

    @BeforeEach
    void setup() {
        service = new PartnerServiceImpl(partners, users, security);
    }

    void actor(User.UserRole role, User.UserStatus status) {
        User actor = new User();
        actor.setRole(role);
        actor.setStatus(status);
        when(security.getCurrentUserEmail()).thenReturn("admin@example.com");
        when(users.findByEmail("admin@example.com")).thenReturn(Optional.of(actor));
    }

    void admin() { actor(User.UserRole.ADMIN, User.UserStatus.ACTIVE); }

    Partner pending() {
        Partner p = new Partner();
        p.setId(1L);
        p.setUserId(2L);
        p.setCompanyName("Original");
        p.setStatus(Partner.PartnerStatus.PENDING);
        p.setCreatedAt(Instant.parse("2026-10-16T00:00:00Z"));
        return p;
    }

    @Test
    void statusOnlyPreservesNameAndUserAndDoesNotWriteUser() {
        admin();
        Partner p = pending();
        when(partners.findLockedById(1L)).thenReturn(Optional.of(p));
        var result = service.update(1L, new UpdatePartnerRequest(null, Partner.PartnerStatus.ACTIVE));
        assertEquals("ACTIVE", result.status());
        assertEquals("Original", result.companyName());
        assertEquals(2L, result.userId());
        verify(partners).flush();
        verify(users, never()).save(any());
    }

    @Test
    void nameOnlyTrimsAndPreservesStatus() {
        admin();
        when(partners.findLockedById(1L)).thenReturn(Optional.of(pending()));
        var result = service.update(1L, new UpdatePartnerRequest("  New name  ", null));
        assertEquals("New name", result.companyName());
        assertEquals("PENDING", result.status());
    }

    @Test
    void emptyPatchDoesNotTouchPartner() {
        admin();
        assertThrows(InvalidRequestException.class,
            () -> service.update(1L, new UpdatePartnerRequest(null, null)));
        verifyNoInteractions(partners);
    }

    @Test
    void blankNameDoesNotTouchPartner() {
        admin();
        assertThrows(InvalidRequestException.class,
            () -> service.update(1L, new UpdatePartnerRequest("   ", Partner.PartnerStatus.ACTIVE)));
        verifyNoInteractions(partners);
    }

    @Test
    void missingUpdatePartnerIsNotFoundAndDoesNotFlush() {
        admin();
        when(partners.findLockedById(999L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class,
            () -> service.update(999L, new UpdatePartnerRequest(null, Partner.PartnerStatus.ACTIVE)));
        verify(partners, never()).flush();
    }

    @Test
    void missingDetailIsNotFound() {
        admin();
        when(partners.findById(999L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.getById(999L));
        verify(partners, never()).flush();
    }

    @Test
    void detailReturnsSafeResponseWithoutWriteLock() {
        admin();
        when(partners.findById(1L)).thenReturn(Optional.of(pending()));
        var result = service.getById(1L);
        assertEquals(1L, result.id());
        assertEquals(2L, result.userId());
        assertEquals("PENDING", result.status());
        verify(partners, never()).findLockedById(anyLong());
        verify(partners, never()).flush();
    }

    @Test
    void lockedAdminCannotUpdate() {
        actor(User.UserRole.ADMIN, User.UserStatus.LOCKED);
        assertThrows(AccessDeniedException.class,
            () -> service.update(1L, new UpdatePartnerRequest(null, Partner.PartnerStatus.ACTIVE)));
        verifyNoInteractions(partners);
    }

    @Test
    void downgradedAdminCannotRead() {
        actor(User.UserRole.GUEST, User.UserStatus.ACTIVE);
        assertThrows(AccessDeniedException.class, () -> service.getById(1L));
        verifyNoInteractions(partners);
    }

    @Test
    void deletedActorCannotRead() {
        when(security.getCurrentUserEmail()).thenReturn("admin@example.com");
        when(users.findByEmail("admin@example.com")).thenReturn(Optional.empty());
        assertThrows(AccessDeniedException.class, () -> service.getById(1L));
        verifyNoInteractions(partners);
    }

    @Test
    void suspendedCanResumeAndRepeatedSameStatusSucceeds() {
        admin();
        Partner p = pending();
        p.setStatus(Partner.PartnerStatus.SUSPENDED);
        when(partners.findLockedById(1L)).thenReturn(Optional.of(p));
        assertEquals("ACTIVE", service.update(1L,
            new UpdatePartnerRequest(null, Partner.PartnerStatus.ACTIVE)).status());
        assertEquals("ACTIVE", service.update(1L,
            new UpdatePartnerRequest(null, Partner.PartnerStatus.ACTIVE)).status());
        verify(users, never()).save(any());
    }
}
