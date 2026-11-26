package vn.staynest.feature.property;

import java.util.List;
import java.util.Optional;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockTimeoutException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import vn.staynest.exception.InvalidRequestException;
import vn.staynest.exception.ResourceConflictException;
import vn.staynest.exception.ResourceNotFoundException;
import vn.staynest.feature.partneraccount.Partner;
import vn.staynest.feature.partneraccount.PartnerRepository;
import vn.staynest.feature.property.dto.RejectPropertyRequest;
import vn.staynest.feature.user.User;
import vn.staynest.feature.user.UserRepository;
import vn.staynest.security.SecurityUtil;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

                                                                                                        
@ExtendWith(MockitoExtension.class)
class PropertyAdminServiceTest {
    @Mock PropertyRepository properties;
    @Mock PartnerRepository partners;
    @Mock UserRepository users;
    @Mock SecurityUtil security;
    @Mock EntityManager em;
    PropertyAdminService service;

    @BeforeEach void setup() {
        service = new PropertyAdminService(properties, partners, users, security, em);
        var query = mock(jakarta.persistence.Query.class);
        lenient().when(em.createNativeQuery(anyString())).thenReturn(query);
        lenient().when(query.setParameter(anyString(), any())).thenReturn(query);
        lenient().when(query.getSingleResult()).thenReturn(5L, 1L, 0L);
    }

    User admin() {
        User u = new User(); u.setId(1L); u.setRole(User.UserRole.ADMIN); u.setStatus(User.UserStatus.ACTIVE);
        when(security.getCurrentUserEmail()).thenReturn("admin@example.com");
        when(users.findByEmail("admin@example.com")).thenReturn(Optional.of(u));
        return u;
    }

    Property property() {
        Partner partner = new Partner(); partner.setId(7L); partner.setUserId(100L);
        partner.setStatus(Partner.PartnerStatus.ACTIVE);
        Property p = new Property(); p.setId(19L); p.setPartner(partner); p.setName("StayNest");
        p.setPropertyType(Property.PropertyType.HOMESTAY); p.setStatus(Property.PropertyStatus.PENDING);
        return p;
    }

    Property pending() {
        admin();
        Property p = property();
        when(properties.findById(19L)).thenReturn(Optional.of(p));
        when(partners.findLockedById(7L)).thenReturn(Optional.of(p.getPartner()));
        when(properties.findLockedById(19L)).thenReturn(Optional.of(p));
        return p;
    }

    PageRequest page() { return PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "id")); }
    Page<Property> resultPage() { return new PageImpl<>(List.of(property()), page(), 1); }

    @Test void approvePendingActivatesAndClearsOldNote() {
                                                                                  
        Property p = pending(); p.setModerationNote("Old draft note");

                                            
        var result = service.approve(19L);

                                                                             
        assertEquals("ACTIVE", result.property().status());
        assertTrue(p.getEverPublished(), "Approval must preserve publication history for draft deletion checks");
        assertNull(result.moderationNote());
        assertEquals(Partner.PartnerStatus.ACTIVE, p.getPartner().getStatus());
        verify(properties).flush();
        verify(users, never()).save(any());
        verify(partners, never()).save(any());
    }

    @Test void locksPartnerThenPropertyAndRefreshesBeforeDecision() {
        Property p = pending();
        service.approve(19L);
        var order = inOrder(properties, partners, em);
        order.verify(properties).findById(19L);
        order.verify(partners).findLockedById(7L);
        order.verify(em).refresh(p.getPartner());
        order.verify(properties).findLockedById(19L);
        order.verify(em).refresh(p);
        order.verify(properties).flush();
    }

    @Test void rejectStoresTrimmedReasonOnlyInAdminResponse() {
        pending();
        var result = service.reject(19L, new RejectPropertyRequest("  Địa chỉ chưa rõ  "));
        assertEquals("REJECTED", result.property().status());
        assertEquals("Địa chỉ chưa rõ", result.moderationNote());
        verify(properties).flush();
    }

    @Test void adminCanRejectEvenWhenPartnerIsSuspended() {
        Property p = pending(); p.getPartner().setStatus(Partner.PartnerStatus.SUSPENDED);
        assertEquals("REJECTED", service.reject(19L, new RejectPropertyRequest("Thiếu thông tin")).property().status());
    }

    @Test void inactivePartnerCannotBeApproved() {
        Property p = pending();
        for (var status : List.of(Partner.PartnerStatus.PENDING, Partner.PartnerStatus.SUSPENDED)) {
            p.getPartner().setStatus(status);
            assertThrows(ResourceConflictException.class, () -> service.approve(19L));
            assertEquals(Property.PropertyStatus.PENDING, p.getStatus());
        }
        verify(properties, never()).flush();
    }

    @Test void nonPendingCannotBeApprovedOrRejected() {
        Property p = pending();
        for (var status : List.of(Property.PropertyStatus.ACTIVE, Property.PropertyStatus.REJECTED,
                Property.PropertyStatus.INACTIVE)) {
            p.setStatus(status);
            assertThrows(ResourceConflictException.class, () -> service.approve(19L));
            assertThrows(ResourceConflictException.class, () -> service.reject(19L, new RejectPropertyRequest("Reason")));
            assertEquals(status, p.getStatus());
        }
        verify(properties, never()).flush();
    }

    @Test void laterModerationAfterFirstDecisionIs409() {
        pending();
        service.approve(19L);
        assertThrows(ResourceConflictException.class, () -> service.approve(19L));
        assertThrows(ResourceConflictException.class, () -> service.reject(19L, new RejectPropertyRequest("Reason")));
        verify(properties, times(1)).flush();
    }

    @Test void staleJwtRoleOrLockedAdminIs403BeforeReadingProperty() {
        User u = admin(); u.setRole(User.UserRole.PARTNER);
        assertThrows(AccessDeniedException.class, () -> service.approve(19L));
        u.setRole(User.UserRole.ADMIN); u.setStatus(User.UserStatus.LOCKED);
        assertThrows(AccessDeniedException.class, () -> service.reject(19L, new RejectPropertyRequest("Reason")));
        assertThrows(AccessDeniedException.class, () -> service.list(0, 10, null, null));
        verifyNoInteractions(properties, partners, em);
    }

    @Test void deletedAdminIs403() {
        when(security.getCurrentUserEmail()).thenReturn("deleted@example.com");
        when(users.findByEmail("deleted@example.com")).thenReturn(Optional.empty());
        assertThrows(AccessDeniedException.class, () -> service.approve(19L));
        verifyNoInteractions(properties, partners, em);
    }

    @Test void invalidIdIs400BeforeLookup() {
        admin();
        for (Long id : new Long[] {null, 0L, -1L}) {
            assertThrows(InvalidRequestException.class, () -> service.approve(id));
        }
        verifyNoInteractions(properties, partners, em);
    }

    @Test void missingPropertyIs404() {
        admin(); when(properties.findById(999L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.approve(999L));
        verifyNoInteractions(partners, em);
    }

    @Test void propertyDisappearingBeforeLockIs404() {
        admin(); Property p = property();
        when(properties.findById(19L)).thenReturn(Optional.of(p));
        when(partners.findLockedById(7L)).thenReturn(Optional.of(p.getPartner()));
        when(properties.findLockedById(19L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.approve(19L));
        verify(properties, never()).flush();
    }

    @Test void missingParentIs404() {
        admin(); when(properties.findById(19L)).thenReturn(Optional.of(property()));
        when(partners.findLockedById(7L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.approve(19L));
        verify(properties, never()).findLockedById(any());
    }

    @Test void refreshedStateWinsOverStalePendingInPersistenceContext() {
                                                                                               
        Property p = pending();
        doAnswer(call -> { if (call.getArgument(0) == p) p.setStatus(Property.PropertyStatus.REJECTED); return null; })
                .when(em).refresh(any());

                                                                                     
        assertThrows(ResourceConflictException.class, () -> service.approve(19L));
        assertEquals(Property.PropertyStatus.REJECTED, p.getStatus());
        verify(properties, never()).flush();
    }

    @Test void refreshedPartnerSuspensionBlocksApproval() {
        Property p = pending(); Partner partner = p.getPartner();
        doAnswer(call -> { if (call.getArgument(0) == partner) partner.setStatus(Partner.PartnerStatus.SUSPENDED); return null; })
                .when(em).refresh(any());
        assertThrows(ResourceConflictException.class, () -> service.approve(19L));
        assertEquals(Property.PropertyStatus.PENDING, p.getStatus());
        verify(properties, never()).flush();
    }

    @Test void changedOwnerAfterInitialReadIs409() {
        Property p = pending(); Partner other = new Partner(); other.setId(8L);
        doAnswer(call -> { if (call.getArgument(0) == p) p.setPartner(other); return null; })
                .when(em).refresh(any());
        assertThrows(ResourceConflictException.class, () -> service.approve(19L));
        verify(properties, never()).flush();
    }

    @Test void invalidReasonIs400EvenForDirectServiceCalls() {
        admin();
        for (RejectPropertyRequest request : new RejectPropertyRequest[] {null, new RejectPropertyRequest(null),
                new RejectPropertyRequest(" \t "), new RejectPropertyRequest("A".repeat(1001))}) {
            assertThrows(InvalidRequestException.class, () -> service.reject(19L, request));
        }
        verifyNoInteractions(properties, partners, em);
    }

    @Test void reasonAt1000CharactersIsAccepted() {
        pending();
        assertEquals(1000, service.reject(19L, new RejectPropertyRequest("A".repeat(1000))).moderationNote().length());
    }

    @Test void flushFailurePropagatesToTransactionBoundary() {
        pending(); doThrow(new IllegalStateException("simulated insert failure")).when(properties).flush();
        assertThrows(IllegalStateException.class, () -> service.approve(19L));
                                                                                                         
    }

    @Test void lockConflictsBecomeSafeRetryableBusinessConflict() {
        admin(); when(properties.findById(19L)).thenReturn(Optional.of(property()));
        when(partners.findLockedById(7L)).thenThrow(new PessimisticLockingFailureException("SQL secret"));
        var failure = assertThrows(ResourceConflictException.class, () -> service.approve(19L));
        assertEquals("Chỗ nghỉ đang được xử lý, vui lòng thử lại", failure.getMessage());
        verify(properties, never()).flush();
    }

    @Test void refreshLockTimeoutIsAlso409() {
        Property p = pending();
        doAnswer(call -> { if (call.getArgument(0) == p) throw new LockTimeoutException("SQL secret"); return null; })
                .when(em).refresh(any());
        assertThrows(ResourceConflictException.class, () -> service.approve(19L));
        verify(properties, never()).flush();
    }

    @Test void listAllPreservesMetadataAndIncludesAdminNote() {
        admin(); Property p = property(); p.setModerationNote("Internal");
        when(properties.findAll(page())).thenReturn(new PageImpl<>(List.of(p), page(), 1));
        var result = service.list(0, 10, null, null);
        assertEquals(1, result.meta().totalElements());
        assertEquals("Internal", result.content().getFirst().moderationNote());
        verifyNoInteractions(partners, em);
    }

    @Test void listByStatusUsesDerivedQuery() {
        admin(); when(properties.findAllByStatus(Property.PropertyStatus.PENDING, page())).thenReturn(resultPage());
        assertEquals(1, service.list(0, 10, Property.PropertyStatus.PENDING, null).content().size());
        verifyNoInteractions(partners, em);
    }

    @Test void listByPartnerUsesDerivedQuery() {
        admin(); when(partners.existsById(7L)).thenReturn(true);
        when(properties.findAllByPartner_Id(7L, page())).thenReturn(resultPage());
        assertEquals(1, service.list(0, 10, null, 7L).content().size());
        verifyNoInteractions(em);
    }

    @Test void listByStatusAndPartnerUsesDerivedQuery() {
        admin(); when(partners.existsById(7L)).thenReturn(true);
        when(properties.findAllByStatusAndPartner_Id(Property.PropertyStatus.PENDING, 7L, page())).thenReturn(resultPage());
        assertEquals(1, service.list(0, 10, Property.PropertyStatus.PENDING, 7L).content().size());
        verifyNoInteractions(em);
    }

    @Test void invalidPaginationAndFilterAre400() {
        admin();
        assertThrows(InvalidRequestException.class, () -> service.list(-1, 10, null, null));
        assertThrows(InvalidRequestException.class, () -> service.list(0, 0, null, null));
        assertThrows(InvalidRequestException.class, () -> service.list(0, 51, null, null));
        assertThrows(InvalidRequestException.class, () -> service.list(0, 10, null, 0L));
        verifyNoInteractions(properties, partners, em);
    }

    @Test void unknownPartnerFilterIs404() {
        admin(); when(partners.existsById(999L)).thenReturn(false);
        assertThrows(ResourceNotFoundException.class, () -> service.list(0, 10, null, 999L));
        verifyNoInteractions(properties, em);
    }

    @Test void emptyPageIs200DataWithEmptyContentAtServiceLevel() {
        admin(); when(properties.findAll(page())).thenReturn(Page.empty(page()));
        var result = service.list(0, 10, null, null);
        assertTrue(result.content().isEmpty()); assertEquals(0, result.meta().totalElements());
    }
}
