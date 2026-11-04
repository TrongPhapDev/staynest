package vn.staynest.feature.availability;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import jakarta.persistence.EntityManager;
import jakarta.validation.Validation;
import org.junit.jupiter.api.*;
import org.springframework.dao.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;
import vn.staynest.exception.*;
import vn.staynest.feature.availability.dto.*;
import vn.staynest.feature.partner.*;
import vn.staynest.feature.property.*;
import vn.staynest.feature.roomtype.*;
import vn.staynest.feature.user.*;
import vn.staynest.security.SecurityUtil;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

class AvailabilityServiceImplTest {
    static final LocalDate DAY = LocalDate.of(2026, 10, 27);
    static final jakarta.validation.ValidatorFactory FACTORY = Validation.buildDefaultValidatorFactory();
    RoomAvailabilityRepository inventory;
    RoomTypeRepository rooms;
    PropertyRepository properties;
    PartnerRepository partners;
    UserRepository users;
    SecurityUtil security;
    EntityManager em;
    AvailabilityServiceImpl service;
    Clock clock;
    User actor;
    Partner partner;
    Property property;
    RoomType room;
    RoomAvailability row;

    @AfterAll
    static void closeValidation() {
        FACTORY.close();
    }

    AvailabilityServiceImpl withClock(Clock clock) {
        return new AvailabilityServiceImpl(inventory, rooms, properties, partners, users, security, em,
                FACTORY.getValidator(), clock);
    }

    @BeforeEach
    void setup() {
        inventory = mock(RoomAvailabilityRepository.class);
        rooms = mock(RoomTypeRepository.class);
        properties = mock(PropertyRepository.class);
        partners = mock(PartnerRepository.class);
        users = mock(UserRepository.class);
        security = mock(SecurityUtil.class);
        em = mock(EntityManager.class);
        clock = Clock.fixed(Instant.parse("2026-10-26T03:00:00Z"), ZoneOffset.UTC);
        service = withClock(clock);
        actor = new User();
        actor.setId(2L);
        actor.setRole(User.UserRole.PARTNER);
        actor.setStatus(User.UserStatus.ACTIVE);
        partner = new Partner();
        partner.setId(7L);
        partner.setUserId(2L);
        partner.setStatus(Partner.PartnerStatus.ACTIVE);
        property = new Property();
        property.setId(19L);
        property.setPartner(partner);
        property.setStatus(Property.PropertyStatus.PENDING);
        room = new RoomType();
        room.setId(31L);
        room.setProperty(property);
        room.setStatus(RoomType.RoomStatus.INACTIVE);
        row = new RoomAvailability();
        row.setRoomType(room);
        row.setStayDate(DAY);
        row.reviseCapacity(10, new BigDecimal("600000"));
        ReflectionTestUtils.setField(row, "id", 101L);
        ReflectionTestUtils.setField(row, "version", 3L);
        ReflectionTestUtils.setField(row, "roomsAvailable", 7);
        when(security.getCurrentUserEmail()).thenReturn("owner@example.com");
        when(users.findByEmail("owner@example.com")).thenReturn(Optional.of(actor));
        when(rooms.findById(31L)).thenReturn(Optional.of(room));
        when(rooms.findLockedById(31L)).thenReturn(Optional.of(room));
        when(partners.findLockedById(7L)).thenReturn(Optional.of(partner));
        when(properties.findLockedById(19L)).thenReturn(Optional.of(property));
        when(inventory.findLockedByRoomType_IdAndStayDate(eq(31L), any(LocalDate.class))).thenReturn(Optional.of(row));
        when(inventory.saveAndFlush(any())).thenAnswer(call -> {
            RoomAvailability created = call.getArgument(0);
            ReflectionTestUtils.setField(created, "id", 102L);
            ReflectionTestUtils.setField(created, "version", 0L);
            created.onCreate();
            return created;
        });
    }

    UpsertAvailabilityRequest request(int total, Long version) {
        return new UpsertAvailabilityRequest(31L, DAY, total, null, version);
    }

    @Test
    void createsNewDayWithAllRoomsAvailableAndProviderAssignedVersion() {
        when(inventory.findLockedByRoomType_IdAndStayDate(31L, DAY)).thenReturn(Optional.empty());
        var result = service.upsert(request(8, null));
        assertEquals(102L, result.id());
        assertEquals(8, result.totalRooms());
        assertEquals(8, result.roomsAvailable());
        assertEquals(0, result.reservedRooms());
        assertEquals(0L, result.version());
        assertNull(result.priceOverride());
        assertNotNull(result.createdAt());
        assertEquals(Property.PropertyStatus.PENDING, property.getStatus());
        assertEquals(RoomType.RoomStatus.INACTIVE, room.getStatus());
    }

    @Test
    void updatePreservesReservedAndReturnsVersionAfterFlush() {
                                                                          
                                      
        doAnswer(call -> {
            ReflectionTestUtils.setField(row, "version", 4L);
            return null;
        }).when(inventory).flush();
        var result = service.upsert(request(8, 3L));
        assertEquals(8, result.totalRooms());
        assertEquals(5, result.roomsAvailable());
        assertEquals(3, result.reservedRooms());
        assertEquals(4L, result.version());
        assertNull(result.priceOverride());
        verify(inventory, never()).saveAndFlush(any());
    }

    @Test
    void increasingCapacityDoesNotForgetHeldRooms() {
        assertEquals(9, service.upsert(request(12, 3L)).roomsAvailable());
    }

    @Test
    void loweringExactlyToReservedClosesRemainingInventory() {
        assertEquals(0, service.upsert(request(3, 3L)).roomsAvailable());
    }

    @Test
    void loweringBelowReservedIsConflictWithoutMutation() {
        assertThrows(ResourceConflictException.class, () -> service.upsert(request(2, 3L)));
        assertEquals(10, row.getTotalRooms());
        assertEquals(7, row.getRoomsAvailable());
        verify(inventory, never()).flush();
    }

    @Test
    void staleOrMissingVersionForExistingDayIsConflict() {
        assertThrows(ResourceConflictException.class, () -> service.upsert(request(8, null)));
        assertThrows(ResourceConflictException.class, () -> service.upsert(request(8, 2L)));
        verify(inventory, never()).flush();
        assertEquals(10, row.getTotalRooms());
    }

    @Test
    void suppliedVersionForMissingDayDoesNotRecreateIt() {
        when(inventory.findLockedByRoomType_IdAndStayDate(31L, DAY)).thenReturn(Optional.empty());
        assertThrows(ResourceConflictException.class, () -> service.upsert(request(8, 0L)));
        verify(inventory, never()).saveAndFlush(any());
    }

    @Test
    void versionChangedWhileWaitingIsRecheckedAfterRefresh() {
        doAnswer(call -> {
            ReflectionTestUtils.setField(row, "version", 4L);
            return null;
        }).when(em).refresh(row);
        assertThrows(ResourceConflictException.class, () -> service.upsert(request(8, 3L)));
        verify(inventory, never()).flush();
    }

    @Test
    void locksCatalogBeforeInventoryAndChecksFreshData() {
        service.upsert(request(8, 3L));
        var order = inOrder(rooms, partners, properties, inventory, em);
        order.verify(rooms).findById(31L);
        order.verify(partners).findLockedById(7L);
        order.verify(em).refresh(partner);
        order.verify(properties).findLockedById(19L);
        order.verify(em).refresh(property);
        order.verify(rooms).findLockedById(31L);
        order.verify(em).refresh(room);
        order.verify(inventory).findLockedByRoomType_IdAndStayDate(31L, DAY);
        order.verify(em).refresh(row);
        order.verify(inventory).flush();
    }

    @Test
    void invalidInputsAreRejectedBeforeParentQueries() {
        var bad = List.of(new UpsertAvailabilityRequest(null, DAY, 1, null, null),
                new UpsertAvailabilityRequest(0L, DAY, 1, null, null),
                new UpsertAvailabilityRequest(31L, null, 1, null, null),
                new UpsertAvailabilityRequest(31L, DAY, null, null, null),
                new UpsertAvailabilityRequest(31L, DAY, -1, null, null),
                new UpsertAvailabilityRequest(31L, DAY, 1, new BigDecimal("-1"), null),
                new UpsertAvailabilityRequest(31L, DAY, 1, new BigDecimal("1.5"), null),
                new UpsertAvailabilityRequest(31L, DAY, 1, new BigDecimal("1000000000000000"), null),
                new UpsertAvailabilityRequest(31L, DAY, 1, null, -1L));
        for (var input : bad) {
            assertThrows(InvalidRequestException.class, () -> service.upsert(input));
        }
        assertThrows(InvalidRequestException.class, () -> service.upsert(null));
        verifyNoInteractions(rooms, inventory);
    }

    @Test
    void vietnamDateIsUsedInsteadOfUtcCalendarDay() {
        service = withClock(Clock.fixed(Instant.parse("2026-10-26T18:00:00Z"), ZoneOffset.UTC));
        assertThrows(InvalidRequestException.class,
                () -> service.upsert(new UpsertAvailabilityRequest(31L, DAY.minusDays(1), 8, null, 3L)));
        assertEquals(DAY, service.upsert(request(8, 3L)).stayDate());
    }

    @Test
    void crossingMidnightWhileWaitingForInventoryRejectsWrite() {
        var current = new AtomicReference<>(Instant.parse("2026-10-26T16:59:59Z"));
        var changing = mock(Clock.class);
        when(changing.withZone(any())).thenAnswer(call -> Clock.fixed(current.get(), call.getArgument(0)));
        service = withClock(changing);
        row.setStayDate(DAY.minusDays(1));
        doAnswer(call -> {
            current.set(Instant.parse("2026-10-26T17:00:00Z"));
            return null;
        }).when(em).refresh(row);
        assertThrows(InvalidRequestException.class,
                () -> service.upsert(new UpsertAvailabilityRequest(31L, DAY.minusDays(1), 8, null, 3L)));
        verify(inventory, never()).flush();
    }

    @Test
    void zeroOverrideIsValidAndNullRemovesIt() {
        assertEquals(BigDecimal.ZERO,
                service.upsert(new UpsertAvailabilityRequest(31L, DAY, 10, BigDecimal.ZERO, 3L)).priceOverride());
        assertNull(service.upsert(request(10, 3L)).priceOverride());
    }

    @Test
    void corruptStoredCountsAreNotSilentlyRepaired() {
        ReflectionTestUtils.setField(row, "roomsAvailable", 11);
        assertThrows(ResourceConflictException.class, () -> service.upsert(request(12, 3L)));
        verify(inventory, never()).flush();
    }

    @Test
    void wrongOwnerAndMissingRoomAre404BeforeInventory() {
        partner.setUserId(999L);
        assertThrows(ResourceNotFoundException.class, () -> service.upsert(request(8, 3L)));
        when(rooms.findById(31L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.upsert(request(8, 3L)));
        verifyNoInteractions(inventory, em);
    }

    @Test
    void suspendedPartnerAfterWaitIsDeniedAndAdminCannotBypassIt() {
        doAnswer(call -> {
            partner.setStatus(Partner.PartnerStatus.SUSPENDED);
            return null;
        }).when(em).refresh(partner);
        assertThrows(AccessDeniedException.class, () -> service.upsert(request(8, 3L)));
        actor.setRole(User.UserRole.ADMIN);
        assertThrows(ResourceConflictException.class, () -> service.upsert(request(8, 3L)));
        verifyNoInteractions(inventory);
    }

    @Test
    void ownerChangedWhileWaitingIsDenied() {
        doAnswer(call -> {
            partner.setUserId(999L);
            return null;
        }).when(em).refresh(partner);
        assertThrows(ResourceNotFoundException.class, () -> service.upsert(request(8, 3L)));
        verifyNoInteractions(inventory);
    }

    @Test
    void parentRoomChangeAfterLockIsConflict() {
        var other = new Property();
        other.setId(99L);
        doAnswer(call -> {
            room.setProperty(other);
            return null;
        }).when(em).refresh(room);
        assertThrows(ResourceConflictException.class, () -> service.upsert(request(8, 3L)));
        verifyNoInteractions(inventory);
    }

    @Test
    void currentActorLockedOrDemotedCannotWrite() {
        actor.setStatus(User.UserStatus.LOCKED);
        assertThrows(AccessDeniedException.class, () -> service.upsert(request(8, 3L)));
        actor.setStatus(User.UserStatus.ACTIVE);
        actor.setRole(User.UserRole.GUEST);
        assertThrows(AccessDeniedException.class, () -> service.listMine(31L, DAY, DAY.plusDays(1)));
        verifyNoInteractions(inventory, rooms);
    }

    @Test
    void uniqueConflictAndOptimisticFailureAreSafeConflicts() {
        doThrow(new DataIntegrityViolationException("secret SQL")).when(inventory).flush();
        assertFalse(assertThrows(ResourceConflictException.class, () -> service.upsert(request(8, 3L))).getMessage()
                .contains("secret"));
        doThrow(new OptimisticLockingFailureException("secret SQL")).when(inventory).flush();
        assertFalse(assertThrows(ResourceConflictException.class, () -> service.upsert(request(8, 3L))).getMessage()
                .contains("secret"));
    }

    @Test
    void lockFailureReturnsConflictBeforeWrite() {
        when(inventory.findLockedByRoomType_IdAndStayDate(31L, DAY))
                .thenThrow(new PessimisticLockingFailureException("secret SQL"));
        assertFalse(assertThrows(ResourceConflictException.class, () -> service.upsert(request(8, 3L))).getMessage()
                .contains("secret"));
        verify(inventory, never()).flush();
    }

    @Test
    void mineUsesExclusiveToAndReturnsOnlyPersistedDaysWithoutLocks() {
        when(inventory.findAllByRoomType_IdAndStayDateGreaterThanEqualAndStayDateLessThanOrderByStayDateAsc(31L, DAY,
                DAY.plusDays(2))).thenReturn(List.of(row));
        var result = service.listMine(31L, DAY, DAY.plusDays(2));
        assertEquals(1, result.size());
        assertEquals(3, result.getFirst().reservedRooms());
        verifyNoInteractions(partners, properties, em);
        verify(inventory, never()).findLockedByRoomType_IdAndStayDate(any(), any());
        verify(inventory, never()).flush();
    }

    @Test
    void ninetyDaysIsAllowedButBadRangesAre400() {
        when(inventory.findAllByRoomType_IdAndStayDateGreaterThanEqualAndStayDateLessThanOrderByStayDateAsc(any(),
                any(), any())).thenReturn(List.of());
        assertTrue(service.listMine(31L, DAY, DAY.plusDays(90)).isEmpty());
        assertThrows(InvalidRequestException.class, () -> service.listMine(31L, DAY, DAY.plusDays(91)));
        assertThrows(InvalidRequestException.class, () -> service.listMine(31L, DAY, DAY));
        assertThrows(InvalidRequestException.class, () -> service.listMine(31L, DAY, DAY.minusDays(1)));
        assertThrows(InvalidRequestException.class, () -> service.listMine(31L, DAY.minusDays(2), DAY));
        assertThrows(InvalidRequestException.class, () -> service.listMine(0L, DAY, DAY.plusDays(1)));
    }

    @Test
    void mineRejectsAnotherOwnerButAdminMayInspectSuspendedPartner() {
        partner.setUserId(999L);
        assertThrows(ResourceNotFoundException.class, () -> service.listMine(31L, DAY, DAY.plusDays(1)));
        actor.setRole(User.UserRole.ADMIN);
        partner.setStatus(Partner.PartnerStatus.SUSPENDED);
        when(inventory.findAllByRoomType_IdAndStayDateGreaterThanEqualAndStayDateLessThanOrderByStayDateAsc(any(),
                any(), any())).thenReturn(List.of(row));
        assertEquals(1, service.listMine(31L, DAY, DAY.plusDays(1)).size());
        verifyNoInteractions(em);
    }
}
