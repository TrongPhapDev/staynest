package vn.staynest.feature.partneraccount;

import java.util.List;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import vn.staynest.exception.ResourceConflictException;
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
import vn.staynest.feature.partneraccount.dto.UpdatePartnerRequest;
import vn.staynest.feature.user.User;
import vn.staynest.feature.user.UserRepository;
import vn.staynest.security.SecurityUtil;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

                                                                                                    
@ExtendWith(MockitoExtension.class)
class PartnerAdminServiceTest {
    @Mock
    PartnerRepository partners;
    @Mock
    UserRepository users;
    @Mock
    SecurityUtil security;
    PartnerService service;

    @BeforeEach
    void setup() {
        service = new PartnerService(partners, users, security);
    }

    void actor(User.UserRole role, User.UserStatus status) {
        User actor = new User();
        actor.setRole(role);
        actor.setStatus(status);
        when(security.getCurrentUserEmail()).thenReturn("admin@example.com");
        when(users.findByEmail("admin@example.com")).thenReturn(Optional.of(actor));
    }

    void admin() {
        actor(User.UserRole.ADMIN, User.UserStatus.ACTIVE);
    }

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

    @Test
    void listStatusUsesFilteredCountAndSafeDto() {
        admin();
        when(partners.findAllByStatus(eq(Partner.PartnerStatus.PENDING), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(pending()), PageRequest.of(0, 1), 21));
        var result = service.list(0, 1, "id,asc", Partner.PartnerStatus.PENDING);
        assertEquals(1, result.content().size());
        assertEquals(21L, result.meta().totalElements());
        assertEquals(21, result.meta().totalPages());
        assertEquals(2L, result.content().getFirst().userId());
        verify(partners, never()).findAll(any(Pageable.class));
    }

    @Test
    void listAllHasStableSecondaryIdOrdering() {
        admin();
        when(partners.findAll(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(pending()), PageRequest.of(0, 10), 1));
        service.list(0, 10, "companyName,desc", null);
        var captor = ArgumentCaptor.forClass(Pageable.class);
        verify(partners).findAll(captor.capture());
        assertEquals(Sort.Direction.DESC, captor.getValue().getSort().getOrderFor("companyName").getDirection());
        assertEquals(Sort.Direction.ASC, captor.getValue().getSort().getOrderFor("id").getDirection());
    }

    @Test
    void listRejectsInvalidBoundsBeforeRepository() {
        admin();
        for (int[] args : new int[][] { { -1, 10 }, { 0, 0 }, { 0, 51 } }) {
            assertThrows(InvalidRequestException.class, () -> service.list(args[0], args[1], "id,asc", null));
        }
        verifyNoInteractions(partners);
    }

    @Test
    void listRejectsUnknownOrMalformedSort() {
        admin();
        for (String sort : new String[] { null, "id", "id,", "id,up", "passwordHash,asc", "id,asc,extra" }) {
            assertThrows(InvalidRequestException.class, () -> service.list(0, 10, sort, null));
        }
        verifyNoInteractions(partners);
    }

    @Test
    void deletePendingRemovesOnlyPartner() {
        admin();
        Partner partner = pending();
        when(partners.findLockedById(1L)).thenReturn(Optional.of(partner));
        service.delete(1L);
        verify(partners).delete(partner);
        verify(partners).flush();
        verify(users, never()).save(any());
        verify(users, never()).delete(any(vn.staynest.feature.user.User.class));
    }

    @Test
    void deleteActiveAndSuspendedAreConflictsWithoutWrite() {
        admin();
        Partner partner = pending();
        when(partners.findLockedById(1L)).thenReturn(Optional.of(partner));
        for (var status : List.of(Partner.PartnerStatus.ACTIVE, Partner.PartnerStatus.SUSPENDED)) {
            partner.setStatus(status);
            assertThrows(ResourceConflictException.class, () -> service.delete(1L));
        }
        verify(partners, never()).delete(any());
        verify(partners, never()).flush();
    }

    @Test
    void deleteFkFailureIsBusinessConflictWithPreservedCause() {
        admin();
        when(partners.findLockedById(1L)).thenReturn(Optional.of(pending()));
        var cause = new DataIntegrityViolationException("internal FK details");
        doThrow(cause).when(partners).flush();
        var failure = assertThrows(ResourceConflictException.class, () -> service.delete(1L));
        assertSame(cause, failure.getCause());
        assertFalse(failure.getMessage().contains("internal FK details"));
    }

    @Test
    void deleteMissingIs404WithoutWrite() {
        admin();
        when(partners.findLockedById(999L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.delete(999L));
        verify(partners, never()).delete(any());
    }

    @Test
    void lockedActorCannotListOrDelete() {
        actor(User.UserRole.ADMIN, User.UserStatus.LOCKED);
        assertThrows(AccessDeniedException.class, () -> service.list(0, 10, "id,asc", null));
        assertThrows(AccessDeniedException.class, () -> service.delete(1L));
        verifyNoInteractions(partners);
    }
}
