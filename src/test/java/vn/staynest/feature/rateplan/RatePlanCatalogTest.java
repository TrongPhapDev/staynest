package vn.staynest.feature.rateplan;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.*;
import org.springframework.data.domain.*;
import vn.staynest.exception.*;
import vn.staynest.feature.cancellationpolicy.CancellationPolicy;
import vn.staynest.feature.partner.Partner;
import vn.staynest.feature.property.Property;
import vn.staynest.feature.roomtype.*;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

class RatePlanCatalogTest {
    RatePlanRepository plans;RoomTypeRepository rooms;RatePlanCatalogServiceImpl service;RoomType room;RatePlan plan;
    @BeforeEach void setup(){
        plans=mock(RatePlanRepository.class);rooms=mock(RoomTypeRepository.class);service=new RatePlanCatalogServiceImpl(plans,rooms);
        room=new RoomType();room.setId(31L);room.setBasePrice(new BigDecimal("500000"));
        var policy=new CancellationPolicy();policy.setId(11L);policy.setName("Flexible");policy.setFreeCancelBeforeHours(24);policy.setPenaltyPercent(new BigDecimal("50.00"));
        plan=new RatePlan();plan.setId(41L);plan.setName("Saver");plan.setRoomType(room);plan.setCancellationPolicy(policy);plan.setPriceModifierPercent(new BigDecimal("-10.00"));
    }
    @Test void listAppliesFiveActivePredicatesBeforePageAndCountAndCalculatesReference(){
        var pageable=PageRequest.of(1,2,Sort.by(Sort.Direction.DESC,"id"));
        when(rooms.findByIdAndStatusAndProperty_StatusAndProperty_Partner_Status(31L,RoomType.RoomStatus.ACTIVE,Property.PropertyStatus.ACTIVE,Partner.PartnerStatus.ACTIVE))
            .thenReturn(Optional.of(room));
        when(plans.findAllByRoomType_IdAndStatusAndRoomType_StatusAndRoomType_Property_StatusAndRoomType_Property_Partner_StatusAndCancellationPolicy_Status(
            31L,RatePlan.RateStatus.ACTIVE,RoomType.RoomStatus.ACTIVE,Property.PropertyStatus.ACTIVE,Partner.PartnerStatus.ACTIVE,CancellationPolicy.PolicyStatus.ACTIVE,pageable))
            .thenReturn(new PageImpl<>(List.of(plan),pageable,3));
        var result=service.list(31L,1,2);assertEquals(3,result.meta().totalElements());assertEquals(2,result.meta().totalPages());
        var dto=result.content().getFirst();assertEquals(new BigDecimal("450000"),dto.referenceNightlyPrice());assertEquals("VND",dto.currency());
        assertEquals(11L,dto.cancellationPolicy().id());assertEquals(24,dto.cancellationPolicy().freeCancelBeforeHours());
        verify(plans,never()).findAllByRoomType_Id(any(),any());verify(plans,never()).findLockedById(any());
    }
    @Test void publicRoomWithoutEligiblePlansReturnsEmptyPage(){
        when(rooms.findByIdAndStatusAndProperty_StatusAndProperty_Partner_Status(any(),any(),any(),any())).thenReturn(Optional.of(room));
        var pageable=PageRequest.of(0,10,Sort.by(Sort.Direction.DESC,"id"));
        when(plans.findAllByRoomType_IdAndStatusAndRoomType_StatusAndRoomType_Property_StatusAndRoomType_Property_Partner_StatusAndCancellationPolicy_Status(
            any(),any(),any(),any(),any(),any(),eq(pageable))).thenReturn(new PageImpl<>(List.of(),pageable,0));
        assertTrue(service.list(31L,0,10).content().isEmpty());
    }
    @Test void hiddenOrMissingRoomIs404BeforePlanLookup(){
        when(rooms.findByIdAndStatusAndProperty_StatusAndProperty_Partner_Status(any(),any(),any(),any())).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class,()->service.list(31L,0,10));verifyNoInteractions(plans);
    }
    @Test void detailUsesFivePredicatesAndDoesNotTrustPlainIdLookup(){
        when(plans.findByIdAndStatusAndRoomType_StatusAndRoomType_Property_StatusAndRoomType_Property_Partner_StatusAndCancellationPolicy_Status(
            41L,RatePlan.RateStatus.ACTIVE,RoomType.RoomStatus.ACTIVE,Property.PropertyStatus.ACTIVE,Partner.PartnerStatus.ACTIVE,CancellationPolicy.PolicyStatus.ACTIVE))
            .thenReturn(Optional.of(plan));
        assertEquals(new BigDecimal("450000"),service.getById(41L).referenceNightlyPrice());verify(plans,never()).findById(any());verifyNoInteractions(rooms);
    }
    @Test void hiddenOrMissingDetailIsSameOpaque404(){
        when(plans.findByIdAndStatusAndRoomType_StatusAndRoomType_Property_StatusAndRoomType_Property_Partner_StatusAndCancellationPolicy_Status(any(),any(),any(),any(),any(),any()))
            .thenReturn(Optional.empty());
        assertEquals("Không tìm thấy gói giá",assertThrows(ResourceNotFoundException.class,()->service.getById(41L)).getMessage());
    }
    @Test void badIdsAndPaginationNeverQuery(){
        assertThrows(InvalidRequestException.class,()->service.getById(null));assertThrows(InvalidRequestException.class,()->service.getById(0L));
        assertThrows(InvalidRequestException.class,()->service.list(-1L,0,10));assertThrows(InvalidRequestException.class,()->service.list(31L,-1,10));
        assertThrows(InvalidRequestException.class,()->service.list(31L,0,0));assertThrows(InvalidRequestException.class,()->service.list(31L,0,51));verifyNoInteractions(plans,rooms);
    }
}
