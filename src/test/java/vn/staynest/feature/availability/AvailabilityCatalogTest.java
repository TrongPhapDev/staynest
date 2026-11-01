package vn.staynest.feature.availability;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.*;
import vn.staynest.exception.*;
import vn.staynest.feature.partner.Partner;
import vn.staynest.feature.property.Property;
import vn.staynest.feature.roomtype.*;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

class AvailabilityCatalogTest {
    static final LocalDate DAY = LocalDate.of(2026, 10, 29);
    RoomAvailabilityRepository inventory;
    RoomTypeRepository rooms;
    AvailabilityCatalogServiceImpl service;
    RoomType room;

    @BeforeEach
    void setup() {
        inventory = mock(RoomAvailabilityRepository.class);
        rooms = mock(RoomTypeRepository.class);
        service = new AvailabilityCatalogServiceImpl(inventory, rooms,
                Clock.fixed(Instant.parse("2026-10-28T03:00:00Z"), ZoneOffset.UTC));
        room = new RoomType();
        room.setId(31L);
        room.setBasePrice(new BigDecimal("500000"));
        when(rooms.findByIdAndStatusAndProperty_StatusAndProperty_Partner_Status(31L, RoomType.RoomStatus.ACTIVE,
                Property.PropertyStatus.ACTIVE, Partner.PartnerStatus.ACTIVE))
                .thenReturn(Optional.of(room));
    }

    RoomAvailability row(LocalDate day, int total, BigDecimal override) {
        var row = new RoomAvailability();
        row.setRoomType(room);
        row.setStayDate(day);
        row.reviseCapacity(total, override);
        return row;
    }

    @Test
    void publicQueryScopesCatalogAndExclusiveRangeAndUsesOverrideOrBase() {
        var first = row(DAY, 0, BigDecimal.ZERO);
        var last = row(DAY.plusDays(2), 3, null);
        when(inventory
                .findAllByRoomType_IdAndStayDateGreaterThanEqualAndStayDateLessThanAndRoomType_StatusAndRoomType_Property_StatusAndRoomType_Property_Partner_StatusOrderByStayDateAsc(
                        31L, DAY, DAY.plusDays(3), RoomType.RoomStatus.ACTIVE, Property.PropertyStatus.ACTIVE,
                        Partner.PartnerStatus.ACTIVE))
                .thenReturn(List.of(first, last));
        var result = service.list(31L, DAY, DAY.plusDays(3));
        assertEquals(2, result.size());
        assertEquals(0, result.getFirst().roomsAvailable());
        assertEquals(BigDecimal.ZERO, result.getFirst().effectiveBasePrice());
        assertEquals(new BigDecimal("500000"), result.getLast().effectiveBasePrice());
        assertEquals("VND", result.getLast().currency());
        verify(inventory, never()).findAllByRoomType_IdAndStayDateGreaterThanEqualAndStayDateLessThanOrderByStayDateAsc(
                any(), any(), any());
        verify(inventory, never()).findLockedByRoomType_IdAndStayDate(any(), any());
    }

    @Test
    void positiveOverrideDoesNotApplyRateModifier() {
        when(inventory
                .findAllByRoomType_IdAndStayDateGreaterThanEqualAndStayDateLessThanAndRoomType_StatusAndRoomType_Property_StatusAndRoomType_Property_Partner_StatusOrderByStayDateAsc(
                        any(), any(), any(), any(), any(), any()))
                .thenReturn(List.of(row(DAY, 5, new BigDecimal("600000"))));
        assertEquals(new BigDecimal("600000"), service.list(31L, DAY, DAY.plusDays(1)).getFirst().effectiveBasePrice());
    }

    @Test
    void publicRoomWithoutDaysReturnsEmptyNotSyntheticRows() {
        when(inventory
                .findAllByRoomType_IdAndStayDateGreaterThanEqualAndStayDateLessThanAndRoomType_StatusAndRoomType_Property_StatusAndRoomType_Property_Partner_StatusOrderByStayDateAsc(
                        any(), any(), any(), any(), any(), any()))
                .thenReturn(List.of());
        assertTrue(service.list(31L, DAY, DAY.plusDays(1)).isEmpty());
    }

    @Test
    void hiddenOrMissingRoomIsSame404BeforeInventoryLookup() {
        when(rooms.findByIdAndStatusAndProperty_StatusAndProperty_Partner_Status(any(), any(), any(), any()))
                .thenReturn(Optional.empty());
        assertEquals("Không tìm thấy loại phòng",
                assertThrows(ResourceNotFoundException.class, () -> service.list(31L, DAY, DAY.plusDays(1)))
                        .getMessage());
        verifyNoInteractions(inventory);
    }

    @Test
    void invalidRangeOrParentIs400BeforeQueries() {
        assertThrows(InvalidRequestException.class, () -> service.list(null, DAY, DAY.plusDays(1)));
        assertThrows(InvalidRequestException.class, () -> service.list(0L, DAY, DAY.plusDays(1)));
        assertThrows(InvalidRequestException.class, () -> service.list(31L, null, DAY));
        assertThrows(InvalidRequestException.class, () -> service.list(31L, DAY, null));
        assertThrows(InvalidRequestException.class, () -> service.list(31L, DAY, DAY));
        assertThrows(InvalidRequestException.class, () -> service.list(31L, DAY, DAY.plusDays(91)));
        assertThrows(InvalidRequestException.class, () -> service.list(31L, DAY.minusDays(2), DAY));
        verifyNoInteractions(inventory, rooms);
    }

    @Test
    void ninetyDayWindowIsAllowed() {
        when(inventory
                .findAllByRoomType_IdAndStayDateGreaterThanEqualAndStayDateLessThanAndRoomType_StatusAndRoomType_Property_StatusAndRoomType_Property_Partner_StatusOrderByStayDateAsc(
                        any(), any(), any(), any(), any(), any()))
                .thenReturn(List.of());
        assertTrue(service.list(31L, DAY, DAY.plusDays(90)).isEmpty());
    }

    @Test
    void dayBoundaryUsesVietnamNotUtc() {
        service = new AvailabilityCatalogServiceImpl(inventory, rooms,
                Clock.fixed(Instant.parse("2026-10-28T18:00:00Z"), ZoneOffset.UTC));
        assertThrows(InvalidRequestException.class, () -> service.list(31L, DAY.minusDays(1), DAY));
        verifyNoInteractions(rooms, inventory);
    }
}
