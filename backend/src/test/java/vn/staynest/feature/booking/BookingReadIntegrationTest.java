package vn.staynest.feature.booking;

import vn.staynest.feature.booking.read.BookingReadService;

import java.math.BigDecimal;
import java.util.List;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import vn.staynest.feature.user.User;
import vn.staynest.feature.property.Property;
import vn.staynest.feature.partneraccount.Partner;
import vn.staynest.feature.roomtype.RoomType;
import vn.staynest.feature.rateplan.RatePlan;
import vn.staynest.feature.booking.dto.*;
import vn.staynest.exception.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

   
                                                                         
                     
   
@AutoConfigureMockMvc
@Import({ BookingControllerIntegrationTest.ClockConfig.class, vn.staynest.support.JdbcTestHooks.class })
@org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named = "STAYNEST_MYSQL_TEST_URL", matches = ".+")
class BookingReadIntegrationTest extends BookingControllerIntegrationTest {
    @Autowired
    BookingReadService reads;

    User namedUser(String email, User.UserRole role) {
        return users.findByEmail(email).orElseGet(() -> user(email, role));
    }

    User owner() {
        return namedUser("owner@example.com", User.UserRole.PARTNER);
    }

    User admin() {
        return namedUser("admin@example.com", User.UserRole.ADMIN);
    }

    MockHttpServletRequestBuilder getAs(User user, String path) {
        if (path.startsWith("/api/v1/guest/payments/") || path.matches("/api/v1/guest/bookings/[0-9]+"))
            path = path.replace("/api/v1/guest/", "/api/v1/" + user.getRole().name().toLowerCase() + "/");
        if (user.getRole() == User.UserRole.ADMIN) path = path.replace("/api/v1/partner/", "/api/v1/admin/");
        if (path.equals("/api/v1/guest/bookings")) path = "/api/v1/admin/bookings";
        return get(path).with(authentication(UsernamePasswordAuthenticationToken.authenticated(user.getEmail(), "test",
                List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole())))));
    }

    vn.staynest.dto.ResultPageDTO<BookingSummaryResponse> my(User user, Booking.BookingStatus status, int page,
            int size) {
        return as(user, () -> reads.my(status, page, size, "createdAt,desc"));
    }

    BookingResponse view(User user, Long id) {
        return as(user, () -> reads.detail(id));
    }

    record Catalog(Property property, RoomType room, RatePlan rate) {
    }

    Catalog otherCatalog() {
        var owner = namedUser("other-owner@example.com", User.UserRole.PARTNER);
        var partner = new Partner();
        partner.setUserId(owner.getId());
        partner.setCompanyName("Other partner");
        partner.setStatus(Partner.PartnerStatus.ACTIVE);
        persist(partner);
        var p = new Property();
        p.setPartner(partner);
        p.setName("Other property");
        p.setCity("Hanoi");
        p.setAddress("Other");
        p.setPropertyType(Property.PropertyType.HOTEL);
        p.setStatus(Property.PropertyStatus.ACTIVE);
        persist(p);
        var r = new RoomType();
        r.setProperty(p);
        r.setName("Other room");
        r.setBasePrice(BigDecimal.TEN);
        r.setMaxAdults(2);
        r.setMaxChildren(1);
        r.setStatus(RoomType.RoomStatus.ACTIVE);
        persist(r);
        var plan = new RatePlan();
        plan.setRoomType(r);
        plan.setCancellationPolicy(policy);
        plan.setName("Other rate");
        plan.setStatus(RatePlan.RateStatus.ACTIVE);
        persist(plan);
        for (int i = 0; i < 3; i++) {
            var row = new vn.staynest.feature.availability.RoomAvailability();
            row.setRoomType(r);
            row.setStayDate(day.plusDays(i));
            row.reviseCapacity(5, null);
            persist(row);
        }
        return new Catalog(p, r, plan);
    }

    BookingCreateResult otherOrder(User guest, Catalog catalog, String key) {
        return as(guest,
                () -> bookingService.create(new CreateBookingRequest(catalog.property().getId(), catalog.room().getId(),
                        catalog.rate().getId(), 1, 2, 0, day, day.plusDays(3), "Other guest", "other@example.com",
                        "0901234568", null), key));
    }

    @Test
    void myScopeFiltersBeforePageAndCountAndUsesStableIdTieBreak() throws Exception {
        open(10);
        var first = create("mine-first", 1);
        var other = namedUser("other-guest@example.com", User.UserRole.GUEST);
        as(other, () -> bookingService.create(request(1), "not-mine"));
        tx.executeWithoutResult(
                s -> em.find(RatePlan.class, rate.getId()).setPriceModifierPercent(new BigDecimal("-100")));
        var latest = create("mine-latest", 1);
        var page = my(actor, null, 0, 1);
        assertEquals(2, page.meta().totalElements());
        assertEquals(2, page.meta().totalPages());
        assertEquals(latest.booking().id(), page.content().getFirst().id());
        assertEquals(first.booking().id(), my(actor, null, 1, 1).content().getFirst().id());
        assertEquals(1, my(actor, Booking.BookingStatus.PENDING, 0, 10).meta().totalElements());
        assertEquals(1, my(actor, Booking.BookingStatus.CONFIRMED, 0, 10).meta().totalElements());
        mvc.perform(getAs(actor, "/api/v1/guest/bookings/my").param("userId", other.getId().toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.meta.totalElements").value(2));
    }

    @Test
    void allListsOmitContactAndInternalFields() throws Exception {
        open(3);
        create("private-summary", 1);
        for (var request : List.of(getAs(actor, "/api/v1/guest/bookings/my"),
                getAs(owner(), "/api/v1/partner/bookings/property/" + property.getId()), getAs(admin(), "/api/v1/guest/bookings"))) {
            mvc.perform(request).andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.content[0].contactName").doesNotExist())
                    .andExpect(jsonPath("$.data.content[0].contactEmail").doesNotExist())
                    .andExpect(jsonPath("$.data.content[0].contactPhone").doesNotExist())
                    .andExpect(jsonPath("$.data.content[0].userId").doesNotExist())
                    .andExpect(jsonPath("$.data.content[0].requestHash").doesNotExist())
                    .andExpect(jsonPath("$.data.content[0].details").doesNotExist());
        }
    }

    @Test
    void detailVisibleOnlyToBookerActiveOperationalOwnerOrAdmin() throws Exception {
        open(3);
        Long id = create("detail", 1).booking().id();
        for (User viewer : List.of(actor, owner(), admin())) {
            assertEquals(id, view(viewer, id).id());
            mvc.perform(getAs(viewer, "/api/v1/guest/bookings/" + id)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.contactEmail").value("guest@example.com"));
        }
        for (User wrong : List.of(namedUser("wrong-guest@example.com", User.UserRole.GUEST),
                namedUser("wrong-partner@example.com", User.UserRole.PARTNER))) {
            assertThrows(ResourceNotFoundException.class, () -> view(wrong, id));
            mvc.perform(getAs(wrong, "/api/v1/guest/bookings/" + id)).andExpect(status().isNotFound());
        }
    }

    @Test
    void operationalAndAdminFiltersDoNotCountOtherPropertyOrders() throws Exception {
        open(5);
        create("p1", 1);
        var other = otherCatalog();
        otherOrder(namedUser("second@example.com", User.UserRole.GUEST), other, "p2");
        var page = as(owner(), () -> reads.property(property.getId(), null, 0, 10, "createdAt,desc"));
        assertEquals(1, page.meta().totalElements());
        assertThrows(ResourceNotFoundException.class,
                () -> as(owner(), () -> reads.property(other.property().getId(), null, 0, 10, "createdAt,desc")));
        assertEquals(2, as(admin(), () -> reads.all(null, null, 0, 10, "createdAt,desc")).meta().totalElements());
        assertEquals(1, as(admin(),
                () -> reads.all(other.property().getId(), Booking.BookingStatus.PENDING, 0, 10, "createdAt,desc"))
                .meta().totalElements());
        assertEquals(0,
                as(admin(), () -> reads.all(Long.MAX_VALUE, null, 0, 10, "createdAt,desc")).meta().totalElements());
        assertEquals(0, my(admin(), null, 0, 10).meta().totalElements(), "Admin /my still means own bookings");
        mvc.perform(getAs(admin(), "/api/v1/partner/bookings/property/" + Long.MAX_VALUE)).andExpect(status().isNotFound());
        mvc.perform(getAs(actor, "/api/v1/partner/bookings/property/" + property.getId())).andExpect(status().isForbidden());
    }

    @Test
    void historicalBookingsRemainReadableWhenPropertyHiddenButSuspendedOperatorCannotManage() {
        open(5);
        Long id = create("old-guest", 1).booking().id();
        Long self = as(owner(), () -> bookingService.create(request(1), "owner-as-booker")).booking().id();
        tx.executeWithoutResult(s -> {
            em.find(Property.class, property.getId()).setStatus(Property.PropertyStatus.INACTIVE);
            em.find(Partner.class, property.getPartner().getId()).setStatus(Partner.PartnerStatus.SUSPENDED);
        });
        assertEquals(id, view(actor, id).id());
        assertEquals(id, view(admin(), id).id());
        assertEquals(self, view(owner(), self).id());
        assertThrows(ResourceNotFoundException.class, () -> view(owner(), id));
        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> as(owner(), () -> reads.property(property.getId(), null, 0, 10, "createdAt,desc")));
        assertEquals(2, as(admin(), () -> reads.property(property.getId(), null, 0, 10, "createdAt,desc")).meta()
                .totalElements());
    }

    @Test
    void staleAdminClaimAndLockedDatabaseUserCannotEscalate() throws Exception {
        open(3);
        Long id = create("role", 1).booking().id();
        mvc.perform(get("/api/v1/admin/bookings").with(authentication(UsernamePasswordAuthenticationToken
                .authenticated(actor.getEmail(), "test", List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))))))
                .andExpect(status().isForbidden());
        var victim = namedUser("victim@example.com", User.UserRole.GUEST);
        Long privateId = as(victim, () -> bookingService.create(request(1), "victim-private")).booking().id();
        mvc.perform(get("/api/v1/admin/bookings/" + privateId).with(authentication(UsernamePasswordAuthenticationToken
                .authenticated(actor.getEmail(), "test", List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))))))
                .andExpect(status().isNotFound());
        tx.executeWithoutResult(s -> em.find(User.class, actor.getId()).setStatus(User.UserStatus.LOCKED));
        mvc.perform(getAs(actor, "/api/v1/guest/bookings/my")).andExpect(status().isForbidden());
        mvc.perform(getAs(actor, "/api/v1/guest/bookings/" + id)).andExpect(status().isForbidden());
    }

    @Test
    void overdueDetailExpiresAndRepeatedGetNeverReleasesTwice() {
        open(5);
        var root = create("get-expiry", 1).booking();
        clock.time.set(root.expiresAt());
        assertEquals("EXPIRED", view(actor, root.id()).status());
        assertEquals("EXPIRED", view(actor, root.id()).status());
        stock().forEach(row -> {
            assertEquals(5, row.getRoomsAvailable());
            assertEquals(2L, row.getVersion());
        });
        var next = create("operator-expiry", 1).booking();
        clock.time.set(next.expiresAt());
        var page = as(owner(),
                () -> reads.property(property.getId(), Booking.BookingStatus.EXPIRED, 0, 10, "createdAt,desc"));
        assertEquals(2, page.meta().totalElements());
        assertTrue(page.content().stream().allMatch(row -> row.status().equals("EXPIRED")));
        stock().forEach(row -> {
            assertEquals(5, row.getRoomsAvailable());
            assertEquals(4L, row.getVersion());
        });
    }

    @Test
    void logicalStatusFilterCountsDueRowsBeforePageAndOnlyExpiresSelectedRows() {
        open(10);
        var a = create("filter-a", 1).booking();
        create("filter-b", 1);
        create("filter-c", 1);
        clock.time.set(a.expiresAt());
        assertEquals(0, my(actor, Booking.BookingStatus.PENDING, 0, 10).meta().totalElements());
        assertEquals(3,
                bookings.findAll().stream().filter(root -> root.getStatus() == Booking.BookingStatus.PENDING).count());
        var expired = my(actor, Booking.BookingStatus.EXPIRED, 0, 1);
        assertEquals(3, expired.meta().totalElements());
        assertEquals("EXPIRED", expired.content().getFirst().status());
        assertEquals(1,
                bookings.findAll().stream().filter(root -> root.getStatus() == Booking.BookingStatus.EXPIRED).count());
        stock().forEach(row -> assertEquals(8, row.getRoomsAvailable()));
        my(actor, Booking.BookingStatus.EXPIRED, 1, 1);
        my(actor, Booking.BookingStatus.EXPIRED, 2, 1);
        stock().forEach(row -> assertEquals(10, row.getRoomsAvailable()));
    }

    @Test
    void unauthorizedReadsNeverExpireAnotherUsersOrder() {
        open(4);
        var root = create("unauthorized-expiry", 1).booking();
        clock.time.set(root.expiresAt());
        var wrong = namedUser("wrong@example.com", User.UserRole.GUEST);
        assertThrows(ResourceNotFoundException.class, () -> view(wrong, root.id()));
        assertEquals(0, my(wrong, null, 0, 10).meta().totalElements());
        assertEquals(Booking.BookingStatus.PENDING, bookings.findById(root.id()).orElseThrow().getStatus());
        stock().forEach(row -> assertEquals(3, row.getRoomsAvailable()));
    }

    @Test
    void concurrentGetListAndReplayExpireOnlyOnce() throws Exception {
        open(4);
        var root = create("get-and-replay", 1).booking();
        clock.time.set(root.expiresAt());
        race(3, index -> {
            if (index == 0) {
                return view(actor, root.id());
            }
            if (index == 1) {
                return create("get-and-replay", 1);
            }
            return my(actor, null, 0, 10);
        });
        stock().forEach(row -> {
            assertEquals(4, row.getRoomsAvailable());
            assertEquals(2L, row.getVersion());
        });
        assertEquals(1, bookings.count());
    }

    @Test
    void lateExpiryDatabaseFailureRollsBackRootInventoryAndVersion() {
        open(4);
        var root = create("expiry-failure", 1).booking();
        clock.time.set(root.expiresAt());
        jdbc.execute(
                "CREATE TRIGGER read_expiry_failure BEFORE UPDATE ON room_availability FOR EACH ROW BEGIN IF NEW.stay_date='"
                        + day.plusDays(1)
                        + "' THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='injected expiry failure'; END IF; END");
        try {
            assertThrows(ResourceConflictException.class, () -> view(actor, root.id()));
        } finally {
            jdbc.execute("DROP TRIGGER IF EXISTS read_expiry_failure");
        }
        assertEquals(Booking.BookingStatus.PENDING, bookings.findById(root.id()).orElseThrow().getStatus());
        stock().forEach(row -> {
            assertEquals(3, row.getRoomsAvailable());
            assertEquals(1L, row.getVersion());
        });
        assertEquals("EXPIRED", view(actor, root.id()).status());
        stock().forEach(row -> assertEquals(4, row.getRoomsAvailable()));
    }

    @Test
    void normalSummaryPageHasFixedStatementCountNoBookingLoadsAndNoWrites() {
        open(20);
        for (int i = 0; i < 10; i++) {
            create("page-" + i, 1);
        }
        var statistics = em.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();
        try {
            assertEquals(10, my(actor, null, 0, 10).content().size());
            assertEquals(4, statistics.getPrepareStatementCount());
            assertEquals(0, statistics.getEntityStatistics(Booking.class.getName()).getLoadCount());
            assertEquals(0, statistics.getEntityStatistics(BookingDetail.class.getName()).getLoadCount());
            assertEquals(0, statistics.getEntityUpdateCount());
            assertEquals(0, statistics.getEntityInsertCount());
        } finally {
            statistics.setStatisticsEnabled(false);
        }
        stock().forEach(row -> assertEquals(10, row.getRoomsAvailable()));
    }

    @Test
    void detailUsesStoredSnapshotNotCurrentCatalog() {
        open(3);
        var root = create("historical-price", 1).booking();
        tx.executeWithoutResult(s -> {
            em.find(RatePlan.class, rate.getId()).setPriceModifierPercent(new BigDecimal("100"));
            em.find(vn.staynest.feature.cancellationpolicy.CancellationPolicy.class, policy.getId())
                    .setName("New policy");
        });
        var response = view(actor, root.id());
        assertEquals(root.totalPrice(), response.totalPrice());
        assertEquals("Snapshot source", response.policySnapshot().policyName());
    }

    @Test
    void paginationBoundsEmptyPageAndBadFiltersHaveExplicitResponses() throws Exception {
        open(3);
        create("validation", 1);
        var empty = my(actor, null, 10, 1);
        assertEquals(1, empty.meta().totalElements());
        assertTrue(empty.content().isEmpty());
        for (String key : List.of("status", "sort", "size", "page")) {
            String value = switch (key) {
                case "status" -> "INVALID";
                case "sort" -> "contactEmail,asc";
                case "size" -> "51";
                default -> "-1";
            };
            mvc.perform(getAs(actor, "/api/v1/guest/bookings/my").param(key, value)).andExpect(status().isBadRequest());
        }
        mvc.perform(getAs(actor, "/api/v1/guest/bookings/0")).andExpect(status().isBadRequest());
        mvc.perform(getAs(actor, "/api/v1/guest/bookings/" + Long.MAX_VALUE)).andExpect(status().isNotFound());
    }
}
