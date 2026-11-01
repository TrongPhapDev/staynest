package vn.staynest.feature.availability;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import jakarta.persistence.EntityManager;
import jakarta.validation.Validation;
import org.junit.jupiter.api.*;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.dao.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.*;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import vn.staynest.exception.*;
import vn.staynest.feature.availability.dto.*;
import vn.staynest.feature.partner.*;
import vn.staynest.feature.property.*;
import vn.staynest.feature.roomtype.*;
import vn.staynest.feature.user.*;
import vn.staynest.security.SecurityUtil;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

class AvailabilityBulkTest {
    static final LocalDate DAY=LocalDate.of(2026,10,29);
    static final jakarta.validation.ValidatorFactory FACTORY=Validation.buildDefaultValidatorFactory();
    RoomAvailabilityRepository inventory;RoomTypeRepository rooms;PropertyRepository properties;PartnerRepository partners;
    UserRepository users;SecurityUtil security;EntityManager em;AvailabilityServiceImpl service;Clock clock;
    User actor;Partner partner;Property property;RoomType room;
    Map<LocalDate,RoomAvailability> rows;
    @AfterAll static void closeValidator(){FACTORY.close();}
    @BeforeEach void setup(){
        inventory=mock(RoomAvailabilityRepository.class);rooms=mock(RoomTypeRepository.class);properties=mock(PropertyRepository.class);
        partners=mock(PartnerRepository.class);users=mock(UserRepository.class);security=mock(SecurityUtil.class);em=mock(EntityManager.class);
        clock=Clock.fixed(Instant.parse("2026-10-28T03:00:00Z"),ZoneOffset.UTC);service=withClock(clock);
        actor=new User();actor.setId(2L);actor.setRole(User.UserRole.PARTNER);actor.setStatus(User.UserStatus.ACTIVE);
        partner=new Partner();partner.setId(7L);partner.setUserId(2L);partner.setStatus(Partner.PartnerStatus.ACTIVE);
        property=new Property();property.setId(19L);property.setPartner(partner);property.setStatus(Property.PropertyStatus.PENDING);
        room=new RoomType();room.setId(31L);room.setProperty(property);room.setStatus(RoomType.RoomStatus.INACTIVE);
        when(security.getCurrentUserEmail()).thenReturn("owner@example.com");when(users.findByEmail("owner@example.com")).thenReturn(Optional.of(actor));
        when(rooms.findById(31L)).thenReturn(Optional.of(room));when(rooms.findLockedById(31L)).thenReturn(Optional.of(room));
        when(partners.findLockedById(7L)).thenReturn(Optional.of(partner));when(properties.findLockedById(19L)).thenReturn(Optional.of(property));
        rows=new HashMap<>();
        when(inventory.findLockedByRoomType_IdAndStayDate(eq(31L),any())).thenAnswer(call->Optional.ofNullable(rows.get(call.getArgument(1))));
        when(inventory.save(any())).thenAnswer(call->{RoomAvailability row=call.getArgument(0);ReflectionTestUtils.setField(row,"id",100L+row.getStayDate().getDayOfMonth());
            ReflectionTestUtils.setField(row,"version",0L);row.onCreate();return row;});
    }
    AvailabilityServiceImpl withClock(Clock clock){return new AvailabilityServiceImpl(inventory,rooms,properties,partners,users,security,em,FACTORY.getValidator(),clock);}
    BulkAvailabilityRequest.Item item(LocalDate day,int total,Long version){return new BulkAvailabilityRequest.Item(day,total,null,version);}
    BulkAvailabilityRequest request(BulkAvailabilityRequest.Item... items){return new BulkAvailabilityRequest(31L,List.of(items));}
    RoomAvailability existing(LocalDate day){
        var row=new RoomAvailability();row.setRoomType(room);row.setStayDate(day);row.reviseCapacity(10,new BigDecimal("600000"));
        ReflectionTestUtils.setField(row,"id",100L+day.getDayOfMonth());ReflectionTestUtils.setField(row,"version",3L);ReflectionTestUtils.setField(row,"roomsAvailable",7);
        rows.put(day,row);return row;
    }
    @Test void mixedBatchPreservesReservedCreatesNewRowsAndClearsOverride(){
        var row=existing(DAY);doAnswer(call->{ReflectionTestUtils.setField(row,"version",4L);return null;}).when(inventory).flush();
        var result=service.bulk(request(item(DAY.plusDays(1),5,null),item(DAY,8,3L)));
        assertEquals(List.of(DAY,DAY.plusDays(1)),result.stream().map(AvailabilityResponse::stayDate).toList());
        assertEquals(5,result.getFirst().roomsAvailable());assertEquals(3,result.getFirst().reservedRooms());assertNull(result.getFirst().priceOverride());
        assertEquals(4L,result.getFirst().version());assertEquals(5,result.getLast().roomsAvailable());assertEquals(0L,result.getLast().version());
        verify(inventory,times(1)).save(any());verify(inventory,times(1)).flush();verify(inventory,never()).saveAndFlush(any());
        assertEquals(Property.PropertyStatus.PENDING,property.getStatus());assertEquals(RoomType.RoomStatus.INACTIVE,room.getStatus());
    }
    @Test void allDaysLockedAscendingBeforeAnyInsertAndParentLockedOnce(){
        service.bulk(request(item(DAY.plusDays(2),2,null),item(DAY,2,null),item(DAY.plusDays(1),2,null)));
        var order=inOrder(inventory);order.verify(inventory).findLockedByRoomType_IdAndStayDate(31L,DAY);
        order.verify(inventory).findLockedByRoomType_IdAndStayDate(31L,DAY.plusDays(1));order.verify(inventory).findLockedByRoomType_IdAndStayDate(31L,DAY.plusDays(2));
        order.verify(inventory,times(3)).save(any());order.verify(inventory).flush();
        verify(partners,times(1)).findLockedById(7L);verify(properties,times(1)).findLockedById(19L);verify(rooms,times(1)).findLockedById(31L);
    }
    @Test void staleLastDayDoesNotMutateEarlierManagedRowOrInsertNewDay(){
        var first=existing(DAY);existing(DAY.plusDays(2));
        assertThrows(ResourceConflictException.class,()->service.bulk(request(item(DAY,8,3L),item(DAY.plusDays(1),5,null),item(DAY.plusDays(2),5,2L))));
        assertEquals(10,first.getTotalRooms());assertEquals(7,first.getRoomsAvailable());verify(inventory,never()).save(any());verify(inventory,never()).flush();
    }
    @Test void insufficientCapacityOnLaterDayFailsPreflightBeforeAnyChange(){
        var first=existing(DAY);existing(DAY.plusDays(1));
        assertThrows(ResourceConflictException.class,()->service.bulk(request(item(DAY,8,3L),item(DAY.plusDays(1),2,3L))));
        assertEquals(10,first.getTotalRooms());verify(inventory,never()).flush();
    }
    @Test void duplicateAndPastDaysRejectedBeforeLocks(){
        assertThrows(InvalidRequestException.class,()->service.bulk(request(item(DAY,1,null),item(DAY,2,null))));
        assertThrows(InvalidRequestException.class,()->service.bulk(request(item(DAY.minusDays(2),1,null))));verifyNoInteractions(rooms,inventory);
    }
    @Test void emptyOversizedNullItemsAndBadItemValuesAre400(){
        var invalid=List.of(new BulkAvailabilityRequest(31L,List.of()),new BulkAvailabilityRequest(31L,null),
            new BulkAvailabilityRequest(31L,Collections.nCopies(91,item(DAY,1,null))),new BulkAvailabilityRequest(null,List.of(item(DAY,1,null))),
            new BulkAvailabilityRequest(31L,Arrays.asList((BulkAvailabilityRequest.Item)null)),
            request(new BulkAvailabilityRequest.Item(null,1,null,null)),request(item(DAY,-1,null)),request(item(DAY,1,-1L)),
            request(new BulkAvailabilityRequest.Item(DAY,1,new BigDecimal("0.5"),null)));
        for(var input:invalid){assertThrows(InvalidRequestException.class,()->service.bulk(input));}
        assertThrows(InvalidRequestException.class,()->service.bulk(null));verifyNoInteractions(rooms,inventory);
    }
    @Test void ninetyDistinctDatesAreAllowedAndSorted(){
        var items=java.util.stream.IntStream.range(0,90).mapToObj(i->item(DAY.plusDays(89-i),0,null)).toList();
        var result=service.bulk(new BulkAvailabilityRequest(31L,items));assertEquals(90,result.size());assertEquals(DAY,result.getFirst().stayDate());
        assertEquals(DAY.plusDays(89),result.getLast().stayDate());verify(inventory,times(90)).save(any());
    }
    @Test void newRowWithVersionOrExistingRowWithoutVersionIs409(){
        assertThrows(ResourceConflictException.class,()->service.bulk(request(item(DAY,1,0L))));existing(DAY);
        assertThrows(ResourceConflictException.class,()->service.bulk(request(item(DAY,1,null))));verify(inventory,never()).save(any());
    }
    @Test void zeroOverrideAndZeroCapacityArePreserved(){
        var result=service.bulk(request(new BulkAvailabilityRequest.Item(DAY,0,BigDecimal.ZERO,null))).getFirst();
        assertEquals(0,result.roomsAvailable());assertEquals(BigDecimal.ZERO,result.priceOverride());
    }
    @Test void wrongOwnerStopsBeforeInventoryAndAdminMayManageOtherOwner(){
        partner.setUserId(999L);assertThrows(ResourceNotFoundException.class,()->service.bulk(request(item(DAY,1,null))));verifyNoInteractions(inventory);
        actor.setRole(User.UserRole.ADMIN);assertEquals(1,service.bulk(request(item(DAY,1,null))).size());
    }
    @Test void suspendedPartnerAfterWaitAndLockedActorCannotWrite(){
        doAnswer(call->{partner.setStatus(Partner.PartnerStatus.SUSPENDED);return null;}).when(em).refresh(partner);
        assertThrows(AccessDeniedException.class,()->service.bulk(request(item(DAY,1,null))));
        actor.setStatus(User.UserStatus.LOCKED);assertThrows(AccessDeniedException.class,()->service.bulk(request(item(DAY,1,null))));verifyNoInteractions(inventory);
    }
    @Test void midnightOnLaterLockInvalidatesEarlierDayBeforeApply(){
        var current=new AtomicReference<>(Instant.parse("2026-10-28T16:59:59Z"));var changing=mock(Clock.class);
        when(changing.withZone(any())).thenAnswer(call->Clock.fixed(current.get(),call.getArgument(0)));service=withClock(changing);
        var first=existing(DAY.minusDays(1));var last=existing(DAY);
        doAnswer(call->{current.set(Instant.parse("2026-10-28T17:00:00Z"));return null;}).when(em).refresh(last);
        assertThrows(InvalidRequestException.class,()->service.bulk(request(item(DAY.minusDays(1),8,3L),item(DAY,8,3L))));
        assertEquals(10,first.getTotalRooms());verify(inventory,never()).flush();
    }
    @Test void optimisticAndUniqueFailuresAreSafeConflicts(){
        doThrow(new OptimisticLockingFailureException("secret SQL")).when(inventory).flush();
        assertFalse(assertThrows(ResourceConflictException.class,()->service.bulk(request(item(DAY,1,null)))).getMessage().contains("secret"));
        doThrow(new DataIntegrityViolationException("secret SQL")).when(inventory).flush();
        assertFalse(assertThrows(ResourceConflictException.class,()->service.bulk(request(item(DAY,1,null)))).getMessage().contains("secret"));
    }
    @Test void lockFailureDoesNotWrite(){
        when(inventory.findLockedByRoomType_IdAndStayDate(31L,DAY)).thenThrow(new PessimisticLockingFailureException("secret SQL"));
        assertThrows(ResourceConflictException.class,()->service.bulk(request(item(DAY,1,null))));verify(inventory,never()).save(any());
    }
    @TestConfiguration(proxyBeanMethods=false) @EnableTransactionManagement static class TxConfig { }
    @Test void realSpringTransactionProxyRequestsRollbackOnFlushFailure(){
        var tx=mock(PlatformTransactionManager.class);var status=mock(TransactionStatus.class);
        when(tx.getTransaction(any())).thenReturn(status);doThrow(new DataIntegrityViolationException("secret SQL")).when(inventory).flush();
        try(var context=new AnnotationConfigApplicationContext()){
            context.register(TxConfig.class);context.registerBean(PlatformTransactionManager.class,()->tx);
            context.registerBean(AvailabilityService.class,()->service);context.refresh();
            assertThrows(ResourceConflictException.class,()->context.getBean(AvailabilityService.class).bulk(request(item(DAY,1,null))));
            verify(tx).rollback(status);verify(tx,never()).commit(any());
        }
                                                                                                       
    }
}
