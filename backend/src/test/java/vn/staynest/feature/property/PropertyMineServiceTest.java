package vn.staynest.feature.property;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import vn.staynest.exception.InvalidRequestException;
import vn.staynest.exception.ResourceNotFoundException;
import vn.staynest.feature.partneraccount.Partner;
import vn.staynest.feature.partneraccount.PartnerRepository;
import vn.staynest.feature.user.User;
import vn.staynest.feature.user.UserRepository;
import vn.staynest.security.SecurityUtil;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PropertyMineServiceTest {
    @Mock PropertyRepository properties;
    @Mock PartnerRepository partners;
    @Mock UserRepository users;
    @Mock SecurityUtil security;
    @Mock EntityManager em;
    PropertyService service;

    @BeforeEach void setup() {service=new PropertyService(properties,partners,users,security,em);}
    @AfterEach void noWritesOrWriteLocks() {
        verify(properties,never()).save(any());
        verify(properties,never()).saveAndFlush(any());
        verify(properties,never()).flush();
        verify(properties,never()).delete(any());
        verify(users,never()).findById(any());
        verify(partners,never()).findLockedById(any());
        verify(partners,never()).findLockedByUserId(any());
        verifyNoInteractions(em);
    }
    User actor(User.UserRole role) {
        User u=new User();u.setId(100L);u.setRole(role);u.setStatus(User.UserStatus.ACTIVE);
        when(security.getCurrentUserEmail()).thenReturn("actor@example.com");
        when(users.findByEmail("actor@example.com")).thenReturn(Optional.of(u));
        return u;
    }
    Partner partner() {
        Partner p=new Partner();p.setId(7L);p.setUserId(100L);p.setStatus(Partner.PartnerStatus.ACTIVE);return p;
    }
    Partner own() {
        actor(User.UserRole.PARTNER);Partner p=partner();
        when(partners.findByUserId(100L)).thenReturn(Optional.of(p));return p;
    }
    Property property() {
        Property p=new Property();p.setId(19L);p.setPartner(partner());p.setName("StayNest");
        p.setPropertyType(Property.PropertyType.HOMESTAY);p.setStatus(Property.PropertyStatus.PENDING);return p;
    }
    PageRequest page(int n) {return PageRequest.of(n,10,Sort.by(Sort.Direction.DESC,"id"));}

    @Test void partnerListUsesPartnerIdNotUserIdAndIncludesPending() {
        own();when(properties.findAllByPartner_Id(7L,page(0))).thenReturn(new PageImpl<>(List.of(property()),page(0),1));
        var result=service.listMine(0,10,null);
        assertEquals(1,result.meta().totalElements());assertEquals(7L,result.content().getFirst().partnerId());
        assertEquals("PENDING",result.content().getFirst().status());
        verify(properties,never()).findAll(any(PageRequest.class));
        verify(properties,never()).findAllByPartner_Id(eq(100L),any());
    }
    @Test void partnerDetailUsesOwnerConstraint() {
                                                                                         
        own();
        when(properties.findByIdAndPartner_Id(19L, 7L)).thenReturn(Optional.of(property()));

                                                               
        var result = service.getMineById(19L);

                                                                                        
        assertEquals(19L, result.id());
        assertEquals(7L, result.partnerId());
        verify(properties, never()).findById(any());
    }
    @Test void anotherOwnersOrMissingDetailReturnsSame404WithoutUnscopedLookup() {
                                                                                  
        own();
        when(properties.findByIdAndPartner_Id(999L, 7L)).thenReturn(Optional.empty());

                                                                                             
        var error = assertThrows(ResourceNotFoundException.class, () -> service.getMineById(999L));
        assertEquals("Không tìm thấy chỗ nghỉ", error.getMessage());
        verify(properties, never()).findById(any());
    }

    @Test void concurrentReadsKeepEachRequestsOwnerLocal() throws Exception {
                                                                                                   
        var emailForThread = new ThreadLocal<String>();
        when(security.getCurrentUserEmail()).thenAnswer(call -> emailForThread.get());

        User an = new User();
        an.setId(100L); an.setRole(User.UserRole.PARTNER); an.setStatus(User.UserStatus.ACTIVE);
        User binh = new User();
        binh.setId(200L); binh.setRole(User.UserRole.PARTNER); binh.setStatus(User.UserStatus.ACTIVE);
        Partner anProfile = partner();
        Partner binhProfile = partner();
        binhProfile.setId(8L); binhProfile.setUserId(200L);
        when(users.findByEmail("an@example.com")).thenReturn(Optional.of(an));
        when(users.findByEmail("binh@example.com")).thenReturn(Optional.of(binh));

        var bothInside = new CountDownLatch(2);
        when(partners.findByUserId(anyLong())).thenAnswer(call -> {
            long userId = call.getArgument(0);
            bothInside.countDown();
            if (!bothInside.await(5, TimeUnit.SECONDS)) {
                throw new AssertionError("Both Service calls must overlap before querying properties");
            }
            return Optional.of(userId == 100L ? anProfile : binhProfile);
        });
        when(properties.findAllByPartner_Id(anyLong(), any())).thenAnswer(call -> {
            long partnerId = call.getArgument(0);
            Property p = property();
            p.setPartner(partnerId == 7L ? anProfile : binhProfile);
            p.setId(partnerId == 7L ? 19L : 20L);
            return new PageImpl<>(List.of(p), call.getArgument(1), 1);
        });

        try (var executor = Executors.newFixedThreadPool(2)) {
            var anResult = executor.submit(() -> {
                emailForThread.set("an@example.com");
                try { return service.listMine(0, 10, null); }
                finally { emailForThread.remove(); }
            });
            var binhResult = executor.submit(() -> {
                emailForThread.set("binh@example.com");
                try { return service.listMine(0, 10, null); }
                finally { emailForThread.remove(); }
            });

            assertEquals(7L, anResult.get(10, TimeUnit.SECONDS).content().getFirst().partnerId());
            assertEquals(8L, binhResult.get(10, TimeUnit.SECONDS).content().getFirst().partnerId());
        }
    }
    @Test void adminListsAllWithoutNeedingOwnPartnerProfile() {
        actor(User.UserRole.ADMIN);when(properties.findAll(page(0))).thenReturn(new PageImpl<>(List.of(property()),page(0),1));
        assertEquals(1,service.listMine(0,10,null).content().size());verifyNoInteractions(partners);
    }
    @Test void adminFiltersExistingPartner() {
        actor(User.UserRole.ADMIN);when(partners.existsById(7L)).thenReturn(true);
        when(properties.findAllByPartner_Id(7L,page(0))).thenReturn(new PageImpl<>(List.of(property()),page(0),1));
        assertEquals(7L,service.listMine(0,10,7L).content().getFirst().partnerId());
        verify(partners,never()).findByUserId(any());
    }
    @Test void adminCanInspectPropertyOfSuspendedPartner() {
        actor(User.UserRole.ADMIN);Property p=property();p.getPartner().setStatus(Partner.PartnerStatus.SUSPENDED);
        when(properties.findById(19L)).thenReturn(Optional.of(p));
        assertEquals("PENDING",service.getMineById(19L).status());verifyNoInteractions(partners);
    }
    @Test void adminMissingPartnerFilterIs404() {
        actor(User.UserRole.ADMIN);when(partners.existsById(999L)).thenReturn(false);
        assertThrows(ResourceNotFoundException.class,()->service.listMine(0,10,999L));verifyNoInteractions(properties);
    }
    @Test void partnerCannotProvideFilterEvenOwnId() {
        actor(User.UserRole.PARTNER);
        assertThrows(InvalidRequestException.class,()->service.listMine(0,10,7L));verifyNoInteractions(partners,properties);
    }
    @Test void invalidPaginationIs400() {
        actor(User.UserRole.PARTNER);
        for(int[] p:List.of(new int[]{-1,10},new int[]{0,0},new int[]{0,51}))
            assertThrows(InvalidRequestException.class,()->service.listMine(p[0],p[1],null));
        verifyNoInteractions(partners,properties);
    }
    @Test void zeroOrNegativeFilterIs400() {
        actor(User.UserRole.ADMIN);
        for(long id:List.of(0L,-1L))assertThrows(InvalidRequestException.class,()->service.listMine(0,10,id));
        verifyNoInteractions(partners,properties);
    }
    @Test void emptyOutOfRangePageRetainsCorrectTotal() {
        own();when(properties.findAllByPartner_Id(7L,page(9999))).thenReturn(new PageImpl<>(List.of(),page(9999),3));
        var result=service.listMine(9999,10,null);
        assertTrue(result.content().isEmpty());assertEquals(3,result.meta().totalElements());assertEquals(9999,result.meta().page());
    }
    @Test void pendingAndSuspendedProfileAre403ForPartner() {
        Partner p=own();
        for(var state:List.of(Partner.PartnerStatus.PENDING,Partner.PartnerStatus.SUSPENDED)) {
            p.setStatus(state);
            assertThrows(AccessDeniedException.class,()->service.listMine(0,10,null));
            assertThrows(AccessDeniedException.class,()->service.getMineById(19L));
        }
        verifyNoInteractions(properties);
    }
    @Test void missingPartnerProfileIs404() {
        actor(User.UserRole.PARTNER);when(partners.findByUserId(100L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class,()->service.listMine(0,10,null));
        assertThrows(ResourceNotFoundException.class,()->service.getMineById(19L));verifyNoInteractions(properties);
    }
    @Test void staleGuestRoleOrLockedUserIs403() {
        User u=actor(User.UserRole.GUEST);
        assertThrows(AccessDeniedException.class,()->service.listMine(0,10,null));
        u.setRole(User.UserRole.ADMIN);u.setStatus(User.UserStatus.LOCKED);
        assertThrows(AccessDeniedException.class,()->service.getMineById(19L));verifyNoInteractions(partners,properties);
    }
    @Test void deletedActorIs403() {
        when(security.getCurrentUserEmail()).thenReturn("actor@example.com");
        when(users.findByEmail("actor@example.com")).thenReturn(Optional.empty());
        assertThrows(AccessDeniedException.class,()->service.listMine(0,10,null));
        assertThrows(AccessDeniedException.class,()->service.getMineById(19L));verifyNoInteractions(partners,properties);
    }
    @Test void invalidDetailIdIs400() {
        actor(User.UserRole.ADMIN);
        for(Long id:new Long[]{null,0L,-1L})assertThrows(InvalidRequestException.class,()->service.getMineById(id));
        verifyNoInteractions(partners,properties);
    }
    @Test void adminMissingDetailIs404() {
        actor(User.UserRole.ADMIN);when(properties.findById(999L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class,()->service.getMineById(999L));verifyNoInteractions(partners);
    }
}
