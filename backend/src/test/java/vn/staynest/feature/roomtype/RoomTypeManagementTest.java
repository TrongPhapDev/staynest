package vn.staynest.feature.roomtype;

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
import vn.staynest.feature.property.*;
import vn.staynest.feature.roomtype.dto.UpdateRoomTypeRequest;
import vn.staynest.feature.user.*;
import vn.staynest.security.SecurityUtil;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RoomTypeManagementTest {
    static final jakarta.validation.ValidatorFactory FACTORY = Validation.buildDefaultValidatorFactory();
    RoomTypeRepository rooms;
    PropertyRepository properties;
    PartnerRepository partners;
    UserRepository users;
    EntityManager em;
    SecurityUtil security;
    RoomTypeService service;
    User actor;
    Partner partner;
    Property property;
    RoomType room;
    @AfterAll static void closeValidation() { FACTORY.close(); }
    @BeforeEach void setup() {
        rooms=mock(RoomTypeRepository.class); properties=mock(PropertyRepository.class); partners=mock(PartnerRepository.class);
        users=mock(UserRepository.class); em=mock(EntityManager.class); security=mock(SecurityUtil.class);
        service=new RoomTypeService(rooms,properties,partners,users,security,em,FACTORY.getValidator());
        actor=new User(); actor.setId(2L); actor.setRole(User.UserRole.PARTNER); actor.setStatus(User.UserStatus.ACTIVE);
        partner=new Partner(); partner.setId(7L); partner.setUserId(2L); partner.setStatus(Partner.PartnerStatus.ACTIVE);
        property=new Property(); property.setId(19L); property.setPartner(partner); property.setStatus(Property.PropertyStatus.PENDING);
        room=new RoomType(); room.setId(31L); room.setProperty(property); room.setName("Old");
        room.setMaxAdults(2); room.setBasePrice(new BigDecimal("500000")); room.setStatus(RoomType.RoomStatus.INACTIVE);
        when(security.getCurrentUserEmail()).thenReturn("owner@example.com");
        when(users.findByEmail("owner@example.com")).thenReturn(Optional.of(actor));
        when(rooms.findById(31L)).thenReturn(Optional.of(room)); when(rooms.findLockedById(31L)).thenReturn(Optional.of(room));
        when(partners.findLockedById(7L)).thenReturn(Optional.of(partner));
        when(properties.findLockedById(19L)).thenReturn(Optional.of(property));
    }
    UpdateRoomTypeRequest form() {
        return new UpdateRoomTypeRequest(" New room "," New text ",3,1,new BigDecimal("600000"),RoomType.RoomStatus.ACTIVE);
    }
    @Test void updateMapsOnlyEditableContentAndDoesNotPublishParent() {
        var result=service.update(31L,form());
        assertEquals("New room",result.name()); assertEquals("New text",result.description());
        assertEquals(3,result.maxAdults()); assertEquals(1,result.maxChildren());
        assertEquals(new BigDecimal("600000"),result.basePrice()); assertEquals("ACTIVE",result.status());
        assertSame(property,room.getProperty()); assertEquals(Property.PropertyStatus.PENDING,property.getStatus());
        verify(properties,never()).save(any()); verify(partners,never()).save(any()); verify(users,never()).save(any());
    }
    @Test void locksRefreshesPartnerThenPropertyThenRoomBeforeFlush() {
        service.update(31L,form()); var order=inOrder(rooms,properties,partners,em);
        order.verify(rooms).findById(31L); order.verify(partners).findLockedById(7L); order.verify(em).refresh(partner);
        order.verify(properties).findLockedById(19L); order.verify(em).refresh(property);
        order.verify(rooms).findLockedById(31L); order.verify(em).refresh(room); order.verify(rooms).flush();
    }
    @Test void inactiveUpdateCanClearDescriptionAndSetZeroPrice() {
        var result=service.update(31L,new UpdateRoomTypeRequest("Room",null,1,0,BigDecimal.ZERO,RoomType.RoomStatus.INACTIVE));
        assertNull(result.description()); assertEquals(BigDecimal.ZERO,result.basePrice()); assertEquals("INACTIVE",result.status());
    }
    @Test void invalidDtoCannotMutateWhenCalledDirectly() {
        assertThrows(InvalidRequestException.class,()->service.update(31L,new UpdateRoomTypeRequest(" ",null,0,-1,new BigDecimal("0.5"),null)));
        assertThrows(InvalidRequestException.class,()->service.update(31L,null));
        assertEquals("Old",room.getName()); verify(rooms,never()).flush();
    }
    @Test void deletesInactiveUnreferencedRoomAndFlushesWithoutDeletingParents() {
        service.delete(31L); var order=inOrder(rooms); order.verify(rooms).delete(room); order.verify(rooms).flush();
        verify(properties,never()).delete(any()); verify(partners,never()).delete(any()); verify(users,never()).delete(any(vn.staynest.feature.user.User.class));
    }
    @Test void activeRoomMustBeDeactivatedBeforeDelete() {
        room.setStatus(RoomType.RoomStatus.ACTIVE); assertThrows(ResourceConflictException.class,()->service.delete(31L));
        verify(rooms,never()).delete(any()); verify(rooms,never()).flush();
    }
    @Test void refreshedActiveStatePreventsDeletionUsingStaleInactiveCandidate() {
        doAnswer(call->{room.setStatus(RoomType.RoomStatus.ACTIVE);return null;}).when(em).refresh(room);
        assertThrows(ResourceConflictException.class,()->service.delete(31L)); verify(rooms,never()).delete(any());
    }
    @Test void referencedRoomReturnsSafeConflictAtFlush() {
        doThrow(new DataIntegrityViolationException("secret SQL")).when(rooms).flush();
        var ex=assertThrows(ResourceConflictException.class,()->service.delete(31L));
        assertFalse(ex.getMessage().contains("secret")); verify(rooms).delete(room);
    }
    @Test void adminCanManageAnotherOwnersActivePartner() {
        actor.setRole(User.UserRole.ADMIN); partner.setUserId(999L);
        service.update(31L,new UpdateRoomTypeRequest("Room",null,1,0,BigDecimal.ZERO,RoomType.RoomStatus.INACTIVE));
        service.delete(31L);
    }
    @Test void anotherOwnerDeniedBeforeLocksAndWrites() {
        partner.setUserId(999L); assertThrows(ResourceNotFoundException.class,()->service.update(31L,form()));
        assertThrows(ResourceNotFoundException.class,()->service.delete(31L));
        verifyNoInteractions(partners,em); verify(rooms,never()).flush();
    }
    @Test void suspendedPartnerAfterWaitIsDenied() {
        doAnswer(call->{partner.setStatus(Partner.PartnerStatus.SUSPENDED);return null;}).when(em).refresh(partner);
        assertThrows(AccessDeniedException.class,()->service.delete(31L)); verify(properties,never()).findLockedById(any());
    }
    @Test void adminCannotBypassSuspendedPartnerGuard() {
        actor.setRole(User.UserRole.ADMIN); partner.setStatus(Partner.PartnerStatus.SUSPENDED);
        assertThrows(ResourceConflictException.class,()->service.update(31L,form())); verify(rooms,never()).flush();
    }
    @Test void currentActorRoleAndStatusAreCheckedDespiteJwt() {
        actor.setStatus(User.UserStatus.LOCKED); assertThrows(AccessDeniedException.class,()->service.delete(31L));
        actor.setStatus(User.UserStatus.ACTIVE); actor.setRole(User.UserRole.GUEST);
        assertThrows(AccessDeniedException.class,()->service.delete(31L)); verifyNoInteractions(rooms);
    }
    @Test void ownerChangedDuringWaitIsDenied() {
        doAnswer(call->{partner.setUserId(999L);return null;}).when(em).refresh(partner);
        assertThrows(ResourceNotFoundException.class,()->service.delete(31L)); verify(rooms,never()).delete(any());
    }
    @Test void propertyOwnerChangeAfterLockIsConflict() {
        Partner other=new Partner(); other.setId(99L);
        doAnswer(call->{property.setPartner(other);return null;}).when(em).refresh(property);
        assertThrows(ResourceConflictException.class,()->service.delete(31L)); verify(rooms,never()).delete(any());
    }
    @Test void roomParentChangeAfterLockIsConflict() {
        Property other=new Property(); other.setId(88L);
        doAnswer(call->{room.setProperty(other);return null;}).when(em).refresh(room);
        assertThrows(ResourceConflictException.class,()->service.delete(31L)); verify(rooms,never()).delete(any());
    }
    @Test void missingRoomOrDeletedRoomAfterWaitIs404() {
        when(rooms.findLockedById(31L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class,()->service.delete(31L));
        when(rooms.findById(31L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class,()->service.delete(31L)); verify(rooms,never()).delete(any());
    }
    @Test void invalidIdIs400BeforeQueries() {
        assertThrows(InvalidRequestException.class,()->service.delete(0L));
        assertThrows(InvalidRequestException.class,()->service.update(null,form())); verifyNoInteractions(rooms,partners,properties);
    }
    @Test void lockFailureIsSafeConflictWithoutWrite() {
        when(rooms.findLockedById(31L)).thenThrow(new PessimisticLockingFailureException("secret SQL"));
        var ex=assertThrows(ResourceConflictException.class,()->service.delete(31L));
        assertFalse(ex.getMessage().contains("secret")); verify(rooms,never()).delete(any());
    }
}
