package vn.staynest.feature.property;

import java.math.BigDecimal;
import java.util.Optional;
import jakarta.persistence.EntityManager;
import jakarta.validation.Validation;
import org.junit.jupiter.api.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import vn.staynest.exception.*;
import vn.staynest.feature.partneraccount.*;
import vn.staynest.feature.property.dto.UpdatePropertyRequest;
import vn.staynest.feature.user.*;
import vn.staynest.security.SecurityUtil;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PropertyLifecycleServiceTest {
    static final jakarta.validation.ValidatorFactory FACTORY = Validation.buildDefaultValidatorFactory();
    PropertyRepository properties;
    PartnerRepository partners;
    UserRepository users;
    EntityManager em;
    SecurityUtil security;
    PropertyLifecycleService service;
    User actor;
    Partner partner;
    Property property;

    @AfterAll static void closeValidation() { FACTORY.close(); }

    @BeforeEach void setup() {
        properties = mock(PropertyRepository.class); partners = mock(PartnerRepository.class);
        users = mock(UserRepository.class); security = mock(SecurityUtil.class); em = mock(EntityManager.class);
        var query = mock(jakarta.persistence.Query.class);
        when(em.createNativeQuery(anyString())).thenReturn(query);
        when(query.setParameter(anyString(), any())).thenReturn(query);
        when(query.getSingleResult()).thenReturn(5L, 1L, 0L);
        service = new PropertyLifecycleService(properties, partners, users, security, em, FACTORY.getValidator());
        actor = new User(); actor.setId(2L); actor.setRole(User.UserRole.PARTNER); actor.setStatus(User.UserStatus.ACTIVE);
        partner = new Partner(); partner.setId(7L); partner.setUserId(2L); partner.setStatus(Partner.PartnerStatus.ACTIVE);
        property = new Property(); property.setId(19L); property.setPartner(partner);
        property.setName("Old"); property.setCity("Da Lat"); property.setAddress("12 Example");
        property.setPropertyType(Property.PropertyType.HOMESTAY); property.setStatus(Property.PropertyStatus.PENDING);
        property.onCreate();
        when(security.getCurrentUserEmail()).thenReturn("partner@example.com");
        when(users.findByEmail("partner@example.com")).thenReturn(Optional.of(actor));
        when(properties.findById(19L)).thenReturn(Optional.of(property));
        when(partners.findLockedById(7L)).thenReturn(Optional.of(partner));
        when(properties.findLockedById(19L)).thenReturn(Optional.of(property));
    }

    UpdatePropertyRequest form(String address, Property.PropertyType type) {
        return new UpdatePropertyRequest(" New name ", type, null, "Da Lat", address, null, null, " New description ");
    }

    @Test void activeAddressChangeRequiresReviewAndLocksParentBeforeChild() {
        property.setStatus(Property.PropertyStatus.ACTIVE);
        var result = service.update(19L, form(" 99 New street ", Property.PropertyType.HOMESTAY));
        assertEquals("PENDING", result.status()); assertEquals("99 New street", property.getAddress());
        assertEquals("New name", property.getName()); assertTrue(property.getEverPublished());
        var order = inOrder(partners, properties, em);
        order.verify(properties).findById(19L); order.verify(partners).findLockedById(7L);
        order.verify(em).refresh(partner); order.verify(properties).findLockedById(19L);
        order.verify(em).refresh(property); order.verify(properties).flush();
    }

    @Test void activeTypeChangeRequiresReview() {
        property.setStatus(Property.PropertyStatus.ACTIVE);
        assertEquals("PENDING", service.update(19L, form("12 Example", Property.PropertyType.HOTEL)).status());
    }

    @Test void harmlessEditPreservesActiveAndOwner() {
        property.setStatus(Property.PropertyStatus.ACTIVE);
        var result = service.update(19L, form(" 12 Example ", Property.PropertyType.HOMESTAY));
        assertEquals("ACTIVE", result.status()); assertSame(partner, property.getPartner());
        assertEquals("New description", property.getDescription());
        verify(partners, never()).save(any()); verify(users, never()).save(any());
    }

    @Test void locationChangeCannotBypassReviewUsingCityOrCoordinates() {
        property.setStatus(Property.PropertyStatus.ACTIVE);
        var request = new UpdatePropertyRequest("Stay", Property.PropertyType.HOMESTAY, null,
                "Ha Noi", "12 Example", BigDecimal.ONE, BigDecimal.TEN, null);
        assertEquals("PENDING", service.update(19L, request).status());
    }

    @Test void decimalScaleAloneDoesNotRequireReview() {
        property.setStatus(Property.PropertyStatus.ACTIVE);
        property.setLatitude(new BigDecimal("11.0000000")); property.setLongitude(new BigDecimal("108.0000000"));
        var request = new UpdatePropertyRequest("Stay", Property.PropertyType.HOMESTAY, null,
                "Da Lat", "12 Example", new BigDecimal("11"), new BigDecimal("108.0"), null);
        assertEquals("ACTIVE", service.update(19L, request).status());
    }

    @Test void rejectedEditDoesNotSelfApproveOrClearReasonUntilSubmit() {
        property.setStatus(Property.PropertyStatus.REJECTED); property.setModerationNote("Fix address");
        assertEquals("REJECTED", service.update(19L, form("99 New", Property.PropertyType.HOTEL)).status());
        assertEquals("Fix address", property.getModerationNote());
    }

    @Test void inactiveEditDoesNotReopenAndNullClearsOptionalFields() {
        property.setStatus(Property.PropertyStatus.INACTIVE); property.setDescription("old");
        var request = new UpdatePropertyRequest("Stay", Property.PropertyType.HOTEL, null, "Da Lat", "12", null, null, null);
        assertEquals("INACTIVE", service.update(19L, request).status()); assertNull(property.getDescription());
    }

    @Test void invalidFormCannotMutateEvenWhenCalledWithoutMvc() {
        assertThrows(InvalidRequestException.class, () -> service.update(19L,
                new UpdatePropertyRequest(" ", null, (byte) 6, "", "", BigDecimal.ONE, null, null)));
        assertEquals("Old", property.getName()); verify(properties, never()).flush();
    }

    @Test void rejectedCanResubmitAndClearsNote() {
        property.setStatus(Property.PropertyStatus.REJECTED); property.setModerationNote("Fix");
        assertEquals("PENDING", service.submit(19L).status()); assertNull(property.getModerationNote());
        assertFalse(property.getEverPublished()); verify(properties).flush();
    }

    @Test void inactiveResubmitRetainsPublicationHistory() {
        property.setStatus(Property.PropertyStatus.INACTIVE);
        assertEquals("PENDING", service.submit(19L).status()); assertTrue(property.getEverPublished());
        assertThrows(ResourceConflictException.class, () -> service.delete(19L));
        verify(properties, never()).delete(any());
    }

    @Test void submitReplayIsConflict() {
        property.setStatus(Property.PropertyStatus.REJECTED); service.submit(19L);
        assertThrows(ResourceConflictException.class, () -> service.submit(19L)); verify(properties, times(1)).flush();
    }

    @Test void activeCannotResubmit() {
        property.setStatus(Property.PropertyStatus.ACTIVE);
        assertThrows(ResourceConflictException.class, () -> service.submit(19L)); verify(properties, never()).flush();
    }

    @Test void activeCanDeactivateWithoutDeletingOrTouchingOwner() {
        property.setStatus(Property.PropertyStatus.ACTIVE);
        assertEquals("INACTIVE", service.deactivate(19L).status()); assertTrue(property.getEverPublished());
        verify(properties, never()).delete(any()); verify(users, never()).save(any());
    }

    @Test void deactivateReplayIsConflict() {
        property.setStatus(Property.PropertyStatus.ACTIVE); service.deactivate(19L);
        assertThrows(ResourceConflictException.class, () -> service.deactivate(19L)); verify(properties, times(1)).flush();
    }

    @Test void pendingCannotDeactivate() {
        assertThrows(ResourceConflictException.class, () -> service.deactivate(19L)); verify(properties, never()).flush();
    }

    @Test void pendingDraftCanBeDeletedAndFlushed() {
        service.delete(19L); var order = inOrder(properties);
        order.verify(properties).delete(property); order.verify(properties).flush();
        verify(partners, never()).delete(any()); verify(users, never()).delete(any(vn.staynest.feature.user.User.class));
    }

    @Test void rejectedUnpublishedDraftCanBeDeleted() {
        property.setStatus(Property.PropertyStatus.REJECTED); service.delete(19L); verify(properties).delete(property);
    }

    @Test void publishedPropertyReturningToPendingIsNotDraft() {
        property.markPublished(); assertThrows(ResourceConflictException.class, () -> service.delete(19L));
        verify(properties, never()).delete(any());
    }

    @Test void legacyUnknownPublicationHistoryCannotBeDeleted() {
        var legacy = new Property(); legacy.setId(19L); legacy.setPartner(partner); legacy.setStatus(Property.PropertyStatus.PENDING);
        when(properties.findById(19L)).thenReturn(Optional.of(legacy));
        when(properties.findLockedById(19L)).thenReturn(Optional.of(legacy));
        assertThrows(ResourceConflictException.class, () -> service.delete(19L)); verify(properties, never()).delete(any());
    }

    @Test void activeAndInactiveCannotBeDeleted() {
        for (var status : java.util.List.of(Property.PropertyStatus.ACTIVE, Property.PropertyStatus.INACTIVE)) {
            property.setStatus(status); assertThrows(ResourceConflictException.class, () -> service.delete(19L));
        }
        verify(properties, never()).delete(any());
    }

    @Test void referencedDraftReturnsSafeConflictOnFlush() {
        doThrow(new DataIntegrityViolationException("secret SQL")).when(properties).flush();
        var ex = assertThrows(ResourceConflictException.class, () -> service.delete(19L));
        assertFalse(ex.getMessage().contains("secret")); verify(properties).delete(property);
    }

    @Test void anotherOwnerGets404BeforeLocking() {
        partner.setUserId(999L); assertThrows(ResourceNotFoundException.class, () -> service.submit(19L));
        verify(partners, never()).findLockedById(any()); verify(properties, never()).flush();
    }

    @Test void adminCanManageAnotherOwnersProperty() {
        actor.setRole(User.UserRole.ADMIN); partner.setUserId(999L);
        property.setStatus(Property.PropertyStatus.ACTIVE);
        assertEquals("INACTIVE", service.deactivate(19L).status());
    }

    @Test void suspendedPartnerDeniedAfterRefreshBeforeWrite() {
        doAnswer(call -> { partner.setStatus(Partner.PartnerStatus.SUSPENDED); return null; }).when(em).refresh(partner);
        assertThrows(AccessDeniedException.class, () -> service.delete(19L));
        verify(properties, never()).findLockedById(any()); verify(properties, never()).delete(any());
    }

    @Test void adminCannotEditSuspendedPartnerCatalog() {
        actor.setRole(User.UserRole.ADMIN); partner.setStatus(Partner.PartnerStatus.SUSPENDED);
        assertThrows(ResourceConflictException.class, () -> service.delete(19L));
    }

    @Test void currentLockedOrGuestActorCannotWriteDespiteOldJwt() {
        actor.setStatus(User.UserStatus.LOCKED); assertThrows(AccessDeniedException.class, () -> service.delete(19L));
        actor.setStatus(User.UserStatus.ACTIVE); actor.setRole(User.UserRole.GUEST);
        assertThrows(AccessDeniedException.class, () -> service.delete(19L)); verifyNoInteractions(properties);
    }

    @Test void missingPropertyAndInvalidIdReturnDifferentErrors() {
        when(properties.findById(19L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.submit(19L));
        assertThrows(InvalidRequestException.class, () -> service.submit(0L));
    }

    @Test void refreshedStateWinsOverCandidateBeforeDeactivation() {
        property.setStatus(Property.PropertyStatus.ACTIVE);
        doAnswer(call -> { property.setStatus(Property.PropertyStatus.PENDING); return null; }).when(em).refresh(property);
        assertThrows(ResourceConflictException.class, () -> service.deactivate(19L)); verify(properties, never()).flush();
    }

    @Test void ownerChangeAfterLockIsDetected() {
        doAnswer(call -> { partner.setUserId(888L); return null; }).when(em).refresh(partner);
        assertThrows(ResourceNotFoundException.class, () -> service.delete(19L)); verify(properties, never()).delete(any());
    }

    @Test void lockFailureReturnsRetryableSafeConflict() {
        when(partners.findLockedById(7L)).thenThrow(new PessimisticLockingFailureException("secret SQL"));
        var ex = assertThrows(ResourceConflictException.class, () -> service.delete(19L));
        assertFalse(ex.getMessage().contains("secret")); verify(properties, never()).delete(any());
    }
}
