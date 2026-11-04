package vn.staynest.feature.rateplan;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import jakarta.persistence.EntityManager;
import jakarta.validation.Validation;
import org.junit.jupiter.api.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.data.domain.*;
import org.springframework.security.access.AccessDeniedException;
import vn.staynest.exception.*;
import vn.staynest.feature.cancellationpolicy.*;
import vn.staynest.feature.partner.*;
import vn.staynest.feature.property.*;
import vn.staynest.feature.roomtype.*;
import vn.staynest.feature.user.*;
import vn.staynest.feature.rateplan.dto.*;
import vn.staynest.security.SecurityUtil;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RatePlanServiceImplTest {
    static final jakarta.validation.ValidatorFactory FACTORY=Validation.buildDefaultValidatorFactory();
    RatePlanRepository plans; RoomTypeRepository rooms; PropertyRepository properties;
    PartnerRepository partners; CancellationPolicyRepository policies; UserRepository users;
    SecurityUtil security; EntityManager em; RatePlanServiceImpl service;
    User actor; Partner partner; Property property; RoomType room; CancellationPolicy policy;
    @AfterAll static void closeValidation(){FACTORY.close();}
    @BeforeEach void setup(){
        plans=mock(RatePlanRepository.class);rooms=mock(RoomTypeRepository.class);properties=mock(PropertyRepository.class);
        partners=mock(PartnerRepository.class);policies=mock(CancellationPolicyRepository.class);users=mock(UserRepository.class);
        security=mock(SecurityUtil.class);em=mock(EntityManager.class);
        service=new RatePlanServiceImpl(plans,rooms,properties,partners,policies,users,security,em,FACTORY.getValidator());
        actor=new User();actor.setId(2L);actor.setRole(User.UserRole.PARTNER);actor.setStatus(User.UserStatus.ACTIVE);
        partner=new Partner();partner.setId(7L);partner.setUserId(2L);partner.setStatus(Partner.PartnerStatus.ACTIVE);
        property=new Property();property.setId(19L);property.setPartner(partner);property.setStatus(Property.PropertyStatus.PENDING);
        room=new RoomType();room.setId(31L);room.setProperty(property);room.setStatus(RoomType.RoomStatus.INACTIVE);
        policy=new CancellationPolicy();policy.setId(11L);policy.setStatus(CancellationPolicy.PolicyStatus.ACTIVE);
        when(security.getCurrentUserEmail()).thenReturn("owner@example.com");
        when(users.findByEmail("owner@example.com")).thenReturn(Optional.of(actor));
        when(rooms.findById(31L)).thenReturn(Optional.of(room));when(rooms.findLockedById(31L)).thenReturn(Optional.of(room));
        when(properties.findLockedById(19L)).thenReturn(Optional.of(property));when(partners.findLockedById(7L)).thenReturn(Optional.of(partner));
        when(policies.findLockedById(11L)).thenReturn(Optional.of(policy));
        when(plans.saveAndFlush(any())).thenAnswer(call->{RatePlan plan=call.getArgument(0);plan.setId(41L);plan.onCreate();return plan;});
    }
    CreateRatePlanRequest request(){return new CreateRatePlanRequest(31L,11L," Saver ",false,new BigDecimal("-10"),RatePlan.RateStatus.ACTIVE);}
    @Test void createMapsRoomPolicyFalseRefundableAndExactPercentWithoutChangingParents(){
        var result=service.create(request());
        assertEquals(41L,result.id());assertEquals(31L,result.roomTypeId());assertEquals(11L,result.cancellationPolicyId());
        assertEquals("Saver",result.name());assertFalse(result.isRefundable());assertEquals(new BigDecimal("-10.00"),result.priceModifierPercent());
        assertEquals("ACTIVE",result.status());assertNotNull(result.createdAt());assertEquals(result.createdAt(),result.updatedAt());
        assertEquals(Property.PropertyStatus.PENDING,property.getStatus());assertEquals(RoomType.RoomStatus.INACTIVE,room.getStatus());
        verify(rooms,never()).save(any());verify(policies,never()).save(any());verify(partners,never()).save(any());verify(users,never()).save(any());
    }
    @Test void policyLockPrecedesPartnerPropertyRoomAndInsert(){
        service.create(request());var order=inOrder(policies,partners,properties,rooms,em,plans);
        order.verify(rooms).findById(31L);order.verify(policies).findLockedById(11L);order.verify(em).refresh(policy);
        order.verify(partners).findLockedById(7L);order.verify(em).refresh(partner);
        order.verify(properties).findLockedById(19L);order.verify(em).refresh(property);
        order.verify(rooms).findLockedById(31L);order.verify(em).refresh(room);order.verify(plans).saveAndFlush(any());
    }
    @Test void omittedModifierDefaultsToZeroAndBothBoundariesAreAllowed(){
        assertEquals(new BigDecimal("0.00"),service.create(new CreateRatePlanRequest(31L,11L,"Standard",true,null,RatePlan.RateStatus.INACTIVE)).priceModifierPercent());
        for(String amount:List.of("-100","100","-12.50")){
            var result=service.create(new CreateRatePlanRequest(31L,11L,"Variant",true,new BigDecimal(amount),RatePlan.RateStatus.ACTIVE));
            assertEquals(new BigDecimal(amount).setScale(2),result.priceModifierPercent());assertTrue(result.isRefundable());
        }
    }
    @Test void invalidRequestsAreRejectedBeforeCatalogQueries(){
        var bad=List.of(new CreateRatePlanRequest(null,11L,"Plan",false,BigDecimal.ZERO,RatePlan.RateStatus.ACTIVE),
            new CreateRatePlanRequest(0L,11L,"Plan",false,BigDecimal.ZERO,RatePlan.RateStatus.ACTIVE),
            new CreateRatePlanRequest(31L,null,"Plan",false,BigDecimal.ZERO,RatePlan.RateStatus.ACTIVE),
            new CreateRatePlanRequest(31L,-1L,"Plan",false,BigDecimal.ZERO,RatePlan.RateStatus.ACTIVE),
            new CreateRatePlanRequest(31L,11L," ",false,BigDecimal.ZERO,RatePlan.RateStatus.ACTIVE),
            new CreateRatePlanRequest(31L,11L,"x".repeat(151),false,BigDecimal.ZERO,RatePlan.RateStatus.ACTIVE),
            new CreateRatePlanRequest(31L,11L,"Plan",null,BigDecimal.ZERO,RatePlan.RateStatus.ACTIVE),
            new CreateRatePlanRequest(31L,11L,"Plan",false,new BigDecimal("-100.01"),RatePlan.RateStatus.ACTIVE),
            new CreateRatePlanRequest(31L,11L,"Plan",false,new BigDecimal("100.01"),RatePlan.RateStatus.ACTIVE),
            new CreateRatePlanRequest(31L,11L,"Plan",false,new BigDecimal("1.001"),RatePlan.RateStatus.ACTIVE),
            new CreateRatePlanRequest(31L,11L,"Plan",false,BigDecimal.ZERO,null));
        for(var input:bad){assertThrows(InvalidRequestException.class,()->service.create(input));}
        assertThrows(InvalidRequestException.class,()->service.create(null));verifyNoInteractions(plans,rooms,partners,properties,policies);
    }
    @Test void otherOwnerIs404BeforePolicyLookup(){
        partner.setUserId(999L);assertThrows(ResourceNotFoundException.class,()->service.create(request()));verifyNoInteractions(policies,plans,em);
    }
    @Test void missingRoomIs404(){
        when(rooms.findById(31L)).thenReturn(Optional.empty());assertThrows(ResourceNotFoundException.class,()->service.create(request()));verifyNoInteractions(policies,plans);
    }
    @Test void missingPolicyIs404EvenForNonRefundablePlan(){
        when(policies.findLockedById(11L)).thenReturn(Optional.empty());assertThrows(ResourceNotFoundException.class,()->service.create(request()));verifyNoInteractions(plans,partners);
    }
    @Test void policyDeactivatedWhileWaitingIsConflictBeforeCatalogLocks(){
        doAnswer(call->{policy.setStatus(CancellationPolicy.PolicyStatus.INACTIVE);return null;}).when(em).refresh(policy);
        assertThrows(ResourceConflictException.class,()->service.create(request()));verifyNoInteractions(partners,plans);
    }
    @Test void suspendedPartnerAfterRefreshCannotCreate(){
        doAnswer(call->{partner.setStatus(Partner.PartnerStatus.SUSPENDED);return null;}).when(em).refresh(partner);
        assertThrows(AccessDeniedException.class,()->service.create(request()));verifyNoInteractions(plans);verify(properties,never()).findLockedById(any());
    }
    @Test void adminCanCreateForAnotherOwnerButNotInactivePartner(){
        actor.setRole(User.UserRole.ADMIN);partner.setUserId(999L);service.create(request());
        partner.setStatus(Partner.PartnerStatus.SUSPENDED);assertThrows(ResourceConflictException.class,()->service.create(request()));
        verify(plans,times(1)).saveAndFlush(any());
    }
    @Test void ownerChangedDuringWaitIsRechecked(){
        doAnswer(call->{partner.setUserId(999L);return null;}).when(em).refresh(partner);
        assertThrows(ResourceNotFoundException.class,()->service.create(request()));verifyNoInteractions(plans);
    }
    @Test void propertyOwnerChangeAfterLockIsConflict(){
        Partner other=new Partner();other.setId(88L);
        doAnswer(call->{property.setPartner(other);return null;}).when(em).refresh(property);
        assertThrows(ResourceConflictException.class,()->service.create(request()));verifyNoInteractions(plans);
    }
    @Test void roomParentChangeAfterLockIsConflict(){
        Property other=new Property();other.setId(88L);
        doAnswer(call->{room.setProperty(other);return null;}).when(em).refresh(room);
        assertThrows(ResourceConflictException.class,()->service.create(request()));verifyNoInteractions(plans);
    }
    @Test void roomDeletedWhileWaitingDoesNotCreateOrphan(){
        when(rooms.findLockedById(31L)).thenReturn(Optional.empty());assertThrows(ResourceNotFoundException.class,()->service.create(request()));verifyNoInteractions(plans);
    }
    @Test void lockedDemotedOrMissingActorCannotQueryCatalog(){
        actor.setStatus(User.UserStatus.LOCKED);assertThrows(AccessDeniedException.class,()->service.create(request()));
        actor.setStatus(User.UserStatus.ACTIVE);actor.setRole(User.UserRole.GUEST);assertThrows(AccessDeniedException.class,()->service.create(request()));
        when(users.findByEmail(any())).thenReturn(Optional.empty());assertThrows(AccessDeniedException.class,()->service.listMine(31L,0,10));verifyNoInteractions(plans,rooms);
    }
    @Test void policyLockFailureIsSafeConflict(){
        when(policies.findLockedById(11L)).thenThrow(new PessimisticLockingFailureException("secret SQL"));
        var ex=assertThrows(ResourceConflictException.class,()->service.create(request()));assertFalse(ex.getMessage().contains("secret"));verifyNoInteractions(plans);
    }
    @Test void insertFkFailureEscapesAsSafeConflict(){
        doThrow(new DataIntegrityViolationException("secret SQL")).when(plans).saveAndFlush(any());
        var ex=assertThrows(ResourceConflictException.class,()->service.create(request()));assertFalse(ex.getMessage().contains("secret"));
    }
    RatePlan plan(Long id,RatePlan.RateStatus status){
        RatePlan plan=new RatePlan();plan.setId(id);plan.setRoomType(room);plan.setCancellationPolicy(policy);plan.setName("Plan");plan.setStatus(status);return plan;
    }
    @Test void mineIncludesBothPlanStatesAndInactivePolicyWithoutWriteLocks(){
        policy.setStatus(CancellationPolicy.PolicyStatus.INACTIVE);
        var pageable=PageRequest.of(1,2,Sort.by(Sort.Direction.DESC,"id"));
        when(plans.findAllByRoomType_Id(31L,pageable)).thenReturn(new PageImpl<>(List.of(plan(41L,RatePlan.RateStatus.ACTIVE),plan(40L,RatePlan.RateStatus.INACTIVE)),pageable,4));
        var result=service.listMine(31L,1,2);assertEquals(List.of("ACTIVE","INACTIVE"),result.content().stream().map(RatePlanResponse::status).toList());
        assertEquals(4,result.meta().totalElements());assertEquals(2,result.meta().totalPages());
        verifyNoInteractions(policies,partners,properties,em);verify(rooms,never()).findLockedById(any());verify(plans,never()).saveAndFlush(any());
    }
    @Test void mineRejectsAnotherOwnerBeforePlanQuery(){
        partner.setUserId(999L);assertThrows(ResourceNotFoundException.class,()->service.listMine(31L,0,10));verifyNoInteractions(plans);
    }
    @Test void mineDeniesInactivePartnerButAdminCanInspect(){
        partner.setStatus(Partner.PartnerStatus.SUSPENDED);assertThrows(AccessDeniedException.class,()->service.listMine(31L,0,10));
        actor.setRole(User.UserRole.ADMIN);var pageable=PageRequest.of(0,10,Sort.by(Sort.Direction.DESC,"id"));
        when(plans.findAllByRoomType_Id(31L,pageable)).thenReturn(new PageImpl<>(List.of(),pageable,0));assertTrue(service.listMine(31L,0,10).content().isEmpty());
    }
    @Test void mineRejectsInvalidParentAndPaginationBeforeQuery(){
        assertThrows(InvalidRequestException.class,()->service.listMine(null,0,10));assertThrows(InvalidRequestException.class,()->service.listMine(0L,0,10));
        assertThrows(InvalidRequestException.class,()->service.listMine(31L,-1,10));assertThrows(InvalidRequestException.class,()->service.listMine(31L,0,0));
        assertThrows(InvalidRequestException.class,()->service.listMine(31L,0,51));verifyNoInteractions(rooms,plans);
    }
}
