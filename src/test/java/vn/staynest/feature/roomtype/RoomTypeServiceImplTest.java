package vn.staynest.feature.roomtype;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import jakarta.persistence.EntityManager;
import jakarta.validation.Validation;
import org.junit.jupiter.api.*;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import vn.staynest.exception.*;
import vn.staynest.feature.partner.*;
import vn.staynest.feature.property.*;
import vn.staynest.feature.roomtype.dto.CreateRoomTypeRequest;
import vn.staynest.feature.user.*;
import vn.staynest.security.SecurityUtil;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RoomTypeServiceImplTest {
    static final jakarta.validation.ValidatorFactory FACTORY = Validation.buildDefaultValidatorFactory();
    RoomTypeRepository rooms;
    PropertyRepository properties;
    PartnerRepository partners;
    UserRepository users;
    SecurityUtil security;
    EntityManager em;
    RoomTypeServiceImpl service;
    User actor;
    Partner partner;
    Property property;

    @AfterAll static void closeValidation() { FACTORY.close(); }
    @BeforeEach void setup() {
        rooms = mock(RoomTypeRepository.class); properties = mock(PropertyRepository.class);
        partners = mock(PartnerRepository.class); users = mock(UserRepository.class);
        security = mock(SecurityUtil.class); em = mock(EntityManager.class);
        service = new RoomTypeServiceImpl(rooms, properties, partners, users, security, em, FACTORY.getValidator());
        actor = new User(); actor.setId(2L); actor.setRole(User.UserRole.PARTNER); actor.setStatus(User.UserStatus.ACTIVE);
        partner = new Partner(); partner.setId(7L); partner.setUserId(2L); partner.setStatus(Partner.PartnerStatus.ACTIVE);
        property = new Property(); property.setId(19L); property.setPartner(partner); property.setStatus(Property.PropertyStatus.PENDING);
        when(security.getCurrentUserEmail()).thenReturn("partner@example.com");
        when(users.findByEmail("partner@example.com")).thenReturn(Optional.of(actor));
        when(properties.findById(19L)).thenReturn(Optional.of(property));
        when(partners.findLockedById(7L)).thenReturn(Optional.of(partner));
        when(properties.findLockedById(19L)).thenReturn(Optional.of(property));
        when(rooms.saveAndFlush(any())).thenAnswer(call -> {
            RoomType room = call.getArgument(0); room.setId(31L); room.onCreate(); return room;
        });
    }
    CreateRoomTypeRequest request() {
        return new CreateRoomTypeRequest(19L, " Double room ", " Two beds ", 2, 0,
                new BigDecimal("500000"), RoomType.RoomStatus.ACTIVE);
    }
    @Test void createsRoomWithOwnerPropertyAndMoneyWithoutChangingParents() {
        var response = service.create(request());
        assertAll(() -> assertEquals(31L, response.id()), () -> assertEquals(19L, response.propertyId()),
                () -> assertEquals("Double room", response.name()), () -> assertEquals("Two beds", response.description()),
                () -> assertEquals(new BigDecimal("500000"), response.basePrice()), () -> assertEquals(2, response.maxAdults()),
                () -> assertEquals(0, response.maxChildren()), () -> assertEquals("ACTIVE", response.status()),
                () -> assertNotNull(response.createdAt()), () -> assertEquals(response.createdAt(), response.updatedAt()));
        assertEquals(Property.PropertyStatus.PENDING, property.getStatus());
        verify(properties, never()).save(any()); verify(partners, never()).save(any()); verify(users, never()).save(any());
    }
    @Test void locksAndRefreshesParentBeforeChildThenSaves() {
        service.create(request()); var order = inOrder(properties, partners, em, rooms);
        order.verify(properties).findById(19L); order.verify(partners).findLockedById(7L);
        order.verify(em).refresh(partner); order.verify(properties).findLockedById(19L);
        order.verify(em).refresh(property); order.verify(rooms).saveAndFlush(any());
    }
    @Test void preparingRoomsDoesNotRequirePropertyToBePublic() {
        for (var state : Property.PropertyStatus.values()) {
            property.setStatus(state); service.create(request()); assertEquals(state, property.getStatus());
        }
        verify(rooms, times(4)).saveAndFlush(any());
    }
    @Test void zeroPriceInactiveAndOptionalDescriptionAreSupported() {
        var result = service.create(new CreateRoomTypeRequest(19L, "Room", null, 1, 0, BigDecimal.ZERO, RoomType.RoomStatus.INACTIVE));
        assertEquals(BigDecimal.ZERO, result.basePrice()); assertEquals("INACTIVE", result.status()); assertNull(result.description());
    }
    @Test void rejectsInvalidRequestsEvenWithoutMvc() {
        var invalid = List.of(
                new CreateRoomTypeRequest(null, "Room", null, 1, 0, BigDecimal.ZERO, RoomType.RoomStatus.ACTIVE),
                new CreateRoomTypeRequest(0L, "Room", null, 1, 0, BigDecimal.ZERO, RoomType.RoomStatus.ACTIVE),
                new CreateRoomTypeRequest(19L, " ", null, 1, 0, BigDecimal.ZERO, RoomType.RoomStatus.ACTIVE),
                new CreateRoomTypeRequest(19L, "Room", null, null, 0, BigDecimal.ZERO, RoomType.RoomStatus.ACTIVE),
                new CreateRoomTypeRequest(19L, "Room", null, 0, 0, BigDecimal.ZERO, RoomType.RoomStatus.ACTIVE),
                new CreateRoomTypeRequest(19L, "Room", null, 1, -1, BigDecimal.ZERO, RoomType.RoomStatus.ACTIVE),
                new CreateRoomTypeRequest(19L, "Room", null, 1, null, BigDecimal.ZERO, RoomType.RoomStatus.ACTIVE),
                new CreateRoomTypeRequest(19L, "Room", null, 1, 0, new BigDecimal("-1"), RoomType.RoomStatus.ACTIVE),
                new CreateRoomTypeRequest(19L, "Room", null, 1, 0, new BigDecimal("0.5"), RoomType.RoomStatus.ACTIVE),
                new CreateRoomTypeRequest(19L, "Room", null, 1, 0, new BigDecimal("1000000000000000"), RoomType.RoomStatus.ACTIVE),
                new CreateRoomTypeRequest(19L, "Room", null, 1, 0, null, RoomType.RoomStatus.ACTIVE),
                new CreateRoomTypeRequest(19L, "Room", null, 1, 0, BigDecimal.ZERO, null));
        for (var input : invalid) { assertThrows(InvalidRequestException.class, () -> service.create(input)); }
        assertThrows(InvalidRequestException.class, () -> service.create(null)); verifyNoInteractions(rooms, properties, partners);
    }
    @Test void anotherOwnerGets404BeforeLocksOrInsert() {
        partner.setUserId(999L); assertThrows(ResourceNotFoundException.class, () -> service.create(request()));
        verifyNoInteractions(rooms); verify(partners, never()).findLockedById(any());
    }
    @Test void nonexistentPropertyGets404() {
        when(properties.findById(19L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.create(request())); verifyNoInteractions(rooms);
    }
    @Test void adminCanCreateForAnotherOwnersActivePartner() {
        actor.setRole(User.UserRole.ADMIN); partner.setUserId(999L); assertEquals(19L, service.create(request()).propertyId());
    }
    @Test void partnerSuspendedDuringWaitIsBlockedAfterRefresh() {
        doAnswer(call -> { partner.setStatus(Partner.PartnerStatus.SUSPENDED); return null; }).when(em).refresh(partner);
        assertThrows(AccessDeniedException.class, () -> service.create(request()));
        verify(properties, never()).findLockedById(any()); verifyNoInteractions(rooms);
    }
    @Test void adminCannotCreateForPendingOrSuspendedPartner() {
        actor.setRole(User.UserRole.ADMIN);
        for (var state : List.of(Partner.PartnerStatus.PENDING, Partner.PartnerStatus.SUSPENDED)) {
            partner.setStatus(state); assertThrows(ResourceConflictException.class, () -> service.create(request()));
        }
        verifyNoInteractions(rooms);
    }
    @Test void ownerChangedWhileWaitingIsRechecked() {
        doAnswer(call -> { partner.setUserId(888L); return null; }).when(em).refresh(partner);
        assertThrows(ResourceNotFoundException.class, () -> service.create(request())); verifyNoInteractions(rooms);
    }
    @Test void propertyDeletedWhileWaitingDoesNotProduceOrphanRoom() {
        when(properties.findLockedById(19L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.create(request())); verifyNoInteractions(rooms);
    }
    @Test void parentChangedAfterLockIsConflict() {
        Partner other = new Partner(); other.setId(88L);
        doAnswer(call -> { property.setPartner(other); return null; }).when(em).refresh(property);
        assertThrows(ResourceConflictException.class, () -> service.create(request())); verifyNoInteractions(rooms);
    }
    @Test void lockContentionHasSafeRetryMessage() {
        when(partners.findLockedById(7L)).thenThrow(new PessimisticLockingFailureException("secret SQL"));
        var ex = assertThrows(ResourceConflictException.class, () -> service.create(request()));
        assertFalse(ex.getMessage().contains("secret SQL")); verifyNoInteractions(rooms);
    }
    @Test void flushFailureEscapesInsteadOfReturningSuccess() {
        doThrow(new org.springframework.dao.DataIntegrityViolationException("FK")).when(rooms).saveAndFlush(any());
        var ex = assertThrows(ResourceConflictException.class, () -> service.create(request()));
        assertFalse(ex.getMessage().contains("FK"));
    }
    @Test void currentLockedGuestOrMissingActorCannotCreate() {
        actor.setStatus(User.UserStatus.LOCKED); assertThrows(AccessDeniedException.class, () -> service.create(request()));
        actor.setStatus(User.UserStatus.ACTIVE); actor.setRole(User.UserRole.GUEST);
        assertThrows(AccessDeniedException.class, () -> service.create(request()));
        when(users.findByEmail(any())).thenReturn(Optional.empty());
        assertThrows(AccessDeniedException.class, () -> service.create(request())); verifyNoInteractions(properties, rooms);
    }
    @Test void mineReturnsBothRoomStatesWithStablePaginationAndNoWriteLocks() {
        var pageable = PageRequest.of(1, 2, Sort.by(Sort.Direction.DESC, "id"));
        RoomType active = room(31L, RoomType.RoomStatus.ACTIVE), inactive = room(30L, RoomType.RoomStatus.INACTIVE);
        when(rooms.findAllByProperty_Id(19L, pageable)).thenReturn(new PageImpl<>(List.of(active, inactive), pageable, 4));
        var result = service.listMine(19L, 1, 2);
        assertEquals(List.of("ACTIVE", "INACTIVE"), result.content().stream().map(r -> r.status()).toList());
        assertEquals(4, result.meta().totalElements()); assertEquals(2, result.meta().totalPages());
        verifyNoInteractions(partners, em); verify(properties, never()).findLockedById(any()); verify(rooms, never()).saveAndFlush(any());
    }
    RoomType room(Long id, RoomType.RoomStatus status) {
        RoomType room = new RoomType(); room.setId(id); room.setProperty(property); room.setName("Room");
        room.setMaxAdults(2); room.setBasePrice(BigDecimal.ZERO); room.setStatus(status); return room;
    }
    @Test void mineEmptyPageIs200ShapeNotNotFound() {
        var pageable = PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "id"));
        when(rooms.findAllByProperty_Id(19L, pageable)).thenReturn(new PageImpl<>(List.of(), pageable, 0));
        assertTrue(service.listMine(19L, 0, 10).content().isEmpty());
    }
    @Test void mineCannotReadAnotherOwnersProperty() {
        partner.setUserId(999L); assertThrows(ResourceNotFoundException.class, () -> service.listMine(19L, 0, 10));
        verifyNoInteractions(rooms);
    }
    @Test void mineDeniesSuspendedPartnerButAllowsAdminInspection() {
        partner.setStatus(Partner.PartnerStatus.SUSPENDED);
        assertThrows(AccessDeniedException.class, () -> service.listMine(19L, 0, 10)); actor.setRole(User.UserRole.ADMIN);
        var pageable = PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "id"));
        when(rooms.findAllByProperty_Id(19L, pageable)).thenReturn(new PageImpl<>(List.of(), pageable, 0));
        assertTrue(service.listMine(19L, 0, 10).content().isEmpty()); verifyNoInteractions(partners, em);
    }
    @Test void mineRejectsInvalidPaginationAndPropertyIdBeforeQuery() {
        assertThrows(InvalidRequestException.class, () -> service.listMine(null, 0, 10));
        assertThrows(InvalidRequestException.class, () -> service.listMine(0L, 0, 10));
        assertThrows(InvalidRequestException.class, () -> service.listMine(19L, -1, 10));
        assertThrows(InvalidRequestException.class, () -> service.listMine(19L, 0, 0));
        assertThrows(InvalidRequestException.class, () -> service.listMine(19L, 0, 51)); verifyNoInteractions(properties, rooms);
    }
}
