package vn.staynest.feature.roomtype;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.*;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import vn.staynest.exception.*;
import vn.staynest.feature.property.*;
import vn.staynest.feature.partneraccount.Partner;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RoomTypeCatalogTest {
    RoomTypeRepository rooms; PropertyRepository properties; RoomTypeCatalogService service;
    Property property; RoomType room;
    @BeforeEach void setup() {
        rooms=mock(RoomTypeRepository.class); properties=mock(PropertyRepository.class);
        service=new RoomTypeCatalogService(rooms,properties);
        property=new Property(); property.setId(19L);
        room=new RoomType(); room.setId(31L); room.setProperty(property); room.setName("Double");
        room.setMaxAdults(2); room.setBasePrice(new BigDecimal("500000")); room.setStatus(RoomType.RoomStatus.ACTIVE);
    }
    @Test void listScopesAllThreeStatesInQueryBeforePaginationAndCount() {
        var page=PageRequest.of(1,2,Sort.by(Sort.Direction.DESC,"id"));
        when(properties.findByIdAndStatusAndPartner_Status(19L,Property.PropertyStatus.ACTIVE,Partner.PartnerStatus.ACTIVE))
                .thenReturn(Optional.of(property));
        when(rooms.findAllByProperty_IdAndStatusAndProperty_StatusAndProperty_Partner_Status(19L,RoomType.RoomStatus.ACTIVE,
                Property.PropertyStatus.ACTIVE,Partner.PartnerStatus.ACTIVE,page)).thenReturn(new PageImpl<>(List.of(room),page,3));
        var result=service.list(19L,1,2);
        assertEquals(31L,result.content().getFirst().id()); assertEquals(3,result.meta().totalElements());
        assertEquals(2,result.meta().totalPages()); assertEquals(new BigDecimal("500000"),result.content().getFirst().basePrice());
        verify(rooms,never()).findAll(); verify(rooms,never()).findAllByProperty_Id(any(),any());
    }
    @Test void publicParentWithoutRoomsReturnsEmptyPage() {
        when(properties.findByIdAndStatusAndPartner_Status(any(),any(),any())).thenReturn(Optional.of(property));
        var page=PageRequest.of(0,10,Sort.by(Sort.Direction.DESC,"id"));
        when(rooms.findAllByProperty_IdAndStatusAndProperty_StatusAndProperty_Partner_Status(any(),any(),any(),any(),eq(page)))
                .thenReturn(new PageImpl<>(List.of(),page,0));
        assertTrue(service.list(19L,0,10).content().isEmpty());
    }
    @Test void hiddenOrMissingParentIs404WithoutRoomLookup() {
        when(properties.findByIdAndStatusAndPartner_Status(any(),any(),any())).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class,()->service.list(19L,0,10)); verifyNoInteractions(rooms);
    }
    @Test void detailUsesCombinedVisibilityPredicate() {
        when(rooms.findByIdAndStatusAndProperty_StatusAndProperty_Partner_Status(31L,RoomType.RoomStatus.ACTIVE,
                Property.PropertyStatus.ACTIVE,Partner.PartnerStatus.ACTIVE)).thenReturn(Optional.of(room));
        var result=service.getById(31L); assertEquals(19L,result.propertyId()); assertEquals(2,result.maxAdults());
        verify(rooms,never()).findById(any()); verifyNoInteractions(properties);
    }
    @Test void detailOutsidePublicScopeOrMissingIsSame404() {
        when(rooms.findByIdAndStatusAndProperty_StatusAndProperty_Partner_Status(any(),any(),any(),any())).thenReturn(Optional.empty());
        assertEquals("Không tìm thấy loại phòng",assertThrows(ResourceNotFoundException.class,()->service.getById(31L)).getMessage());
    }
    @Test void invalidIdsAndPaginationAre400WithoutQueries() {
        assertThrows(InvalidRequestException.class,()->service.getById(0L));
        assertThrows(InvalidRequestException.class,()->service.getById(null));
        assertThrows(InvalidRequestException.class,()->service.list(-1L,0,10));
        assertThrows(InvalidRequestException.class,()->service.list(19L,-1,10));
        assertThrows(InvalidRequestException.class,()->service.list(19L,0,0));
        assertThrows(InvalidRequestException.class,()->service.list(19L,0,51)); verifyNoInteractions(rooms,properties);
    }
    @Test void publicDtoHasOnlyCatalogFields() {
        assertEquals(java.util.Set.of("id","propertyId","name","description","maxAdults","maxChildren","basePrice","primaryImageUrl","primaryImageAi"),
                java.util.Arrays.stream(vn.staynest.feature.roomtype.dto.RoomTypePublicResponse.class.getRecordComponents())
                        .map(java.lang.reflect.RecordComponent::getName).collect(java.util.stream.Collectors.toSet()));
    }
}
