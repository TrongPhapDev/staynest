package vn.staynest.feature.rateplan;

import java.math.BigDecimal;
import java.util.Optional;
import jakarta.persistence.EntityManager;
import jakarta.validation.Validation;
import org.junit.jupiter.api.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import vn.staynest.exception.*;
import vn.staynest.feature.cancellationpolicy.*;
import vn.staynest.feature.partner.*;
import vn.staynest.feature.property.*;
import vn.staynest.feature.roomtype.*;
import vn.staynest.feature.user.*;
import vn.staynest.feature.rateplan.dto.UpdateRatePlanRequest;
import vn.staynest.security.SecurityUtil;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RatePlanManagementTest {
    static final jakarta.validation.ValidatorFactory FACTORY=Validation.buildDefaultValidatorFactory();
    RatePlanRepository plans;RoomTypeRepository rooms;PropertyRepository properties;PartnerRepository partners;
    CancellationPolicyRepository policies;UserRepository users;SecurityUtil security;EntityManager em;RatePlanServiceImpl service;
    User actor;Partner partner;Property property;RoomType room;CancellationPolicy oldPolicy;RatePlan plan;
    @AfterAll static void closeValidator(){FACTORY.close();}
    @BeforeEach void setup(){
        plans=mock(RatePlanRepository.class);rooms=mock(RoomTypeRepository.class);properties=mock(PropertyRepository.class);
        partners=mock(PartnerRepository.class);policies=mock(CancellationPolicyRepository.class);users=mock(UserRepository.class);
        security=mock(SecurityUtil.class);em=mock(EntityManager.class);
        service=new RatePlanServiceImpl(plans,rooms,properties,partners,policies,users,security,em,FACTORY.getValidator());
        actor=new User();actor.setId(2L);actor.setRole(User.UserRole.PARTNER);actor.setStatus(User.UserStatus.ACTIVE);
        partner=new Partner();partner.setId(7L);partner.setUserId(2L);partner.setStatus(Partner.PartnerStatus.ACTIVE);
        property=new Property();property.setId(19L);property.setPartner(partner);property.setStatus(Property.PropertyStatus.PENDING);
        room=new RoomType();room.setId(31L);room.setProperty(property);room.setStatus(RoomType.RoomStatus.INACTIVE);
        oldPolicy=policy(11L);plan=new RatePlan();plan.setId(41L);plan.setRoomType(room);plan.setCancellationPolicy(oldPolicy);
        plan.setName("Old");plan.setStatus(RatePlan.RateStatus.INACTIVE);
        when(security.getCurrentUserEmail()).thenReturn("owner@example.com");when(users.findByEmail("owner@example.com")).thenReturn(Optional.of(actor));
        when(plans.findById(41L)).thenReturn(Optional.of(plan));when(plans.findLockedById(41L)).thenReturn(Optional.of(plan));
        when(policies.findLockedById(11L)).thenReturn(Optional.of(oldPolicy));when(partners.findLockedById(7L)).thenReturn(Optional.of(partner));
        when(properties.findLockedById(19L)).thenReturn(Optional.of(property));when(rooms.findLockedById(31L)).thenReturn(Optional.of(room));
    }
    CancellationPolicy policy(Long id){CancellationPolicy p=new CancellationPolicy();p.setId(id);p.setStatus(CancellationPolicy.PolicyStatus.ACTIVE);return p;}
    UpdateRatePlanRequest form(Long policyId,RatePlan.RateStatus status){return new UpdateRatePlanRequest(policyId," New plan ",false,new BigDecimal("-12.50"),status);}
    @Test void updateMapsContentButKeepsRoomAndParentStatuses(){
        var result=service.update(41L,form(11L,RatePlan.RateStatus.ACTIVE));
        assertEquals("New plan",result.name());assertFalse(result.isRefundable());assertEquals(new BigDecimal("-12.50"),result.priceModifierPercent());
        assertEquals("ACTIVE",result.status());assertSame(room,plan.getRoomType());assertEquals(Property.PropertyStatus.PENDING,property.getStatus());
        assertEquals(RoomType.RoomStatus.INACTIVE,room.getStatus());verify(rooms,never()).save(any());verify(policies,never()).save(any());verify(users,never()).save(any());
    }
    @Test void lowerTargetIdIsLockedBeforeOldPolicyThenCatalogAndPlan(){
        var target=policy(5L);when(policies.findLockedById(5L)).thenReturn(Optional.of(target));
        service.update(41L,form(5L,RatePlan.RateStatus.ACTIVE));assertSame(target,plan.getCancellationPolicy());
        var order=inOrder(policies,partners,properties,rooms,plans,em);
        order.verify(plans).findById(41L);order.verify(policies).findLockedById(5L);order.verify(em).refresh(target);
        order.verify(policies).findLockedById(11L);order.verify(em).refresh(oldPolicy);
        order.verify(partners).findLockedById(7L);order.verify(em).refresh(partner);
        order.verify(properties).findLockedById(19L);order.verify(em).refresh(property);
        order.verify(rooms).findLockedById(31L);order.verify(em).refresh(room);
        order.verify(plans).findLockedById(41L);order.verify(em).refresh(plan);order.verify(plans).flush();
    }
    @Test void higherTargetIdIsLockedAfterOldPolicy(){
        var target=policy(20L);when(policies.findLockedById(20L)).thenReturn(Optional.of(target));service.update(41L,form(20L,RatePlan.RateStatus.ACTIVE));
        var order=inOrder(policies);order.verify(policies).findLockedById(11L);order.verify(policies).findLockedById(20L);
    }
    @Test void samePolicyIsLockedOnce(){service.update(41L,form(11L,RatePlan.RateStatus.ACTIVE));verify(policies,times(1)).findLockedById(11L);}
    @Test void inactiveExistingPolicyStillAllowsDeactivation(){
        oldPolicy.setStatus(CancellationPolicy.PolicyStatus.INACTIVE);plan.setStatus(RatePlan.RateStatus.ACTIVE);
        assertEquals("INACTIVE",service.update(41L,form(11L,RatePlan.RateStatus.INACTIVE)).status());
    }
    @Test void inactivePolicyCannotReopenPlan(){
        oldPolicy.setStatus(CancellationPolicy.PolicyStatus.INACTIVE);assertThrows(ResourceConflictException.class,()->service.update(41L,form(11L,RatePlan.RateStatus.ACTIVE)));
        verify(plans,never()).flush();
    }
    @Test void choosingDifferentInactivePolicyIsRejectedEvenForInactivePlan(){
        var target=policy(20L);target.setStatus(CancellationPolicy.PolicyStatus.INACTIVE);when(policies.findLockedById(20L)).thenReturn(Optional.of(target));
        assertThrows(ResourceConflictException.class,()->service.update(41L,form(20L,RatePlan.RateStatus.INACTIVE)));assertSame(oldPolicy,plan.getCancellationPolicy());
    }
    @Test void targetPolicyDeactivatedDuringWaitIsRechecked(){
        var target=policy(20L);when(policies.findLockedById(20L)).thenReturn(Optional.of(target));
        doAnswer(call->{target.setStatus(CancellationPolicy.PolicyStatus.INACTIVE);return null;}).when(em).refresh(target);
        assertThrows(ResourceConflictException.class,()->service.update(41L,form(20L,RatePlan.RateStatus.ACTIVE)));verify(plans,never()).flush();
    }
    @Test void changedPolicyWhileWaitingIsConflictInsteadOfUpdatingUnlockedRelation(){
        var changed=policy(99L);doAnswer(call->{plan.setCancellationPolicy(changed);return null;}).when(em).refresh(plan);
        assertThrows(ResourceConflictException.class,()->service.update(41L,form(11L,RatePlan.RateStatus.ACTIVE)));verify(plans,never()).flush();
    }
    @Test void invalidDtoRejectedBeforeLocks(){
        assertThrows(InvalidRequestException.class,()->service.update(41L,new UpdateRatePlanRequest(11L," ",null,new BigDecimal("100.01"),null)));
        assertThrows(InvalidRequestException.class,()->service.update(41L,null));verifyNoInteractions(plans,policies,partners);
    }
    @Test void deleteInactivePlanWithInactivePolicyDoesNotDeleteParents(){
        oldPolicy.setStatus(CancellationPolicy.PolicyStatus.INACTIVE);service.delete(41L);verify(plans).delete(plan);verify(plans).flush();
        verify(policies,never()).delete(any());verify(rooms,never()).delete(any());verify(properties,never()).delete(any());
    }
    @Test void activeOrRefreshedActivePlanCannotBeDeleted(){
        doAnswer(call->{plan.setStatus(RatePlan.RateStatus.ACTIVE);return null;}).when(em).refresh(plan);
        assertThrows(ResourceConflictException.class,()->service.delete(41L));verify(plans,never()).delete(any());
    }
    @Test void referencedPlanIsSafeConflictAtFlush(){
        doThrow(new DataIntegrityViolationException("secret SQL")).when(plans).flush();
        var ex=assertThrows(ResourceConflictException.class,()->service.delete(41L));assertFalse(ex.getMessage().contains("secret"));
    }
    @Test void wrongOwnerIsOpaque404BeforePolicyLookup(){
        partner.setUserId(999L);var ex=assertThrows(ResourceNotFoundException.class,()->service.delete(41L));
        assertEquals("Không tìm thấy gói giá",ex.getMessage());verifyNoInteractions(policies,em);
    }
    @Test void adminCanManageAnotherOwnerButNotSuspendedPartner(){
        actor.setRole(User.UserRole.ADMIN);partner.setUserId(999L);service.update(41L,form(11L,RatePlan.RateStatus.INACTIVE));
        partner.setStatus(Partner.PartnerStatus.SUSPENDED);assertThrows(ResourceConflictException.class,()->service.delete(41L));verify(plans,never()).delete(any());
    }
    @Test void suspendedPartnerAfterRefreshCannotWrite(){
        doAnswer(call->{partner.setStatus(Partner.PartnerStatus.SUSPENDED);return null;}).when(em).refresh(partner);
        assertThrows(AccessDeniedException.class,()->service.delete(41L));verify(plans,never()).delete(any());
    }
    @Test void ownerChangedDuringWaitIsDeniedBeforeCatalogWrite(){
        doAnswer(call->{partner.setUserId(999L);return null;}).when(em).refresh(partner);
        assertThrows(ResourceNotFoundException.class,()->service.delete(41L));
        verify(properties,never()).findLockedById(any());verify(plans,never()).delete(any());
    }
    @Test void currentLockedOrDemotedActorDenied(){
        actor.setStatus(User.UserStatus.LOCKED);assertThrows(AccessDeniedException.class,()->service.delete(41L));
        actor.setStatus(User.UserStatus.ACTIVE);actor.setRole(User.UserRole.GUEST);assertThrows(AccessDeniedException.class,()->service.delete(41L));verifyNoInteractions(plans);
    }
    @Test void missingPlanOrDeletedAfterWaitIs404(){
        when(plans.findLockedById(41L)).thenReturn(Optional.empty());assertThrows(ResourceNotFoundException.class,()->service.delete(41L));
        when(plans.findById(41L)).thenReturn(Optional.empty());assertThrows(ResourceNotFoundException.class,()->service.delete(41L));verify(plans,never()).delete(any());
    }
    @Test void missingSelectedPolicyIs404(){assertThrows(ResourceNotFoundException.class,()->service.update(41L,form(99L,RatePlan.RateStatus.ACTIVE)));verify(plans,never()).flush();}
    @Test void changedRateRoomAfterRefreshIsConflict(){
        var otherRoom=new RoomType();otherRoom.setId(99L);doAnswer(call->{plan.setRoomType(otherRoom);return null;}).when(em).refresh(plan);
        assertThrows(ResourceConflictException.class,()->service.delete(41L));verify(plans,never()).delete(any());
    }
    @Test void invalidIdAndLockFailureCannotWrite(){
        assertThrows(InvalidRequestException.class,()->service.delete(0L));
        when(plans.findLockedById(41L)).thenThrow(new PessimisticLockingFailureException("secret SQL"));
        var ex=assertThrows(ResourceConflictException.class,()->service.delete(41L));assertFalse(ex.getMessage().contains("secret"));verify(plans,never()).delete(any());
    }
}
