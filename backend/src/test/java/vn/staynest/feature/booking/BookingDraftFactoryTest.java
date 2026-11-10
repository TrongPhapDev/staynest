package vn.staynest.feature.booking;
import vn.staynest.feature.booking.dto.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import org.junit.jupiter.api.*;
import vn.staynest.exception.InvalidRequestException;
import vn.staynest.feature.property.Property;
import vn.staynest.feature.partneraccount.Partner;
import vn.staynest.feature.roomtype.RoomType;
import vn.staynest.feature.rateplan.RatePlan;
import vn.staynest.feature.cancellationpolicy.CancellationPolicy;
import static org.junit.jupiter.api.Assertions.*;

class BookingDraftFactoryTest {
    BookingTestFixture f;

    @BeforeEach
    void setup() {
        f = new BookingTestFixture();
    }

    @AfterEach
    void close() {
        f.close();
    }

    @Test
    void buildsPendingAggregateWithFifteenMinuteExpiryAndEveryNightSnapshot() {
        var draft = f.draft();
        var booking = draft.booking();
        assertEquals(new BigDecimal("2700000"), booking.getOriginalPrice());
        assertEquals(BigDecimal.ZERO, booking.getDiscountAmount());
        assertEquals(booking.getOriginalPrice(), booking.getTotalPrice());
        assertEquals("VND", booking.getCurrency());
        assertEquals(Booking.BookingStatus.PENDING, booking.getStatus());
        assertEquals(f.now.plusSeconds(900), booking.getExpiresAt());
        assertEquals(3, draft.details().size());
        assertEquals(2, draft.details().getFirst().getQuantity());
        assertSame(booking, draft.details().getFirst().getBooking());
        assertSame(booking, draft.policySnapshot().getBooking());
        assertEquals(f.in.plusDays(2), draft.details().getLast().getStayDate());
        assertNull(booking.getId());
    }

    @Test
    void zeroPriceConfirmsImmediatelyWithoutExpiryOrPayment() {
        var nights = List.of(new BookingNightPrice(f.in, BigDecimal.ZERO),
                new BookingNightPrice(f.in.plusDays(1), BigDecimal.ZERO),
                new BookingNightPrice(f.in.plusDays(2), BigDecimal.ZERO));
        var draft = f.factory.create(f.user, f.property, f.room, f.rate, f.command(), nights, f.now);
        assertEquals(Booking.BookingStatus.CONFIRMED, draft.booking().getStatus());
        assertNull(draft.booking().getExpiresAt());
        assertEquals(BigDecimal.ZERO, draft.booking().getTotalPrice());
    }

    @Test
    void catalogEditsDoNotChangeCopiedPolicyOrPriceData() {
        var draft = f.draft();
        var snapshot = draft.policySnapshot();
        f.policy.setName("Changed");
        f.policy.setFreeCancelBeforeHours(0);
        f.policy.setPenaltyPercent(BigDecimal.ZERO);
        f.rate.setRefundable(false);
        assertEquals("Free cancellation 24h", snapshot.getPolicyName());
        assertEquals(24, snapshot.getFreeCancelBeforeHours());
        assertEquals(new BigDecimal("20.50"), snapshot.getPenaltyPercent());
        assertTrue(snapshot.isRefundable());
        assertEquals(Instant.parse("2026-10-31T07:00:00Z"), snapshot.getFreeCancelDeadlineAt());
        assertEquals(new BigDecimal("450000"), draft.details().getFirst().getPricePerNight());
    }

    @Test
    void zeroFreeCancelHoursMeansNullDeadlineAndNonrefundableFlagIsCopied() {
        f.policy.setFreeCancelBeforeHours(0);
        f.rate.setRefundable(false);
        var snapshot = f.draft().policySnapshot();
        assertNull(snapshot.getFreeCancelDeadlineAt());
        assertFalse(snapshot.isRefundable());
        assertEquals(0, snapshot.getFreeCancelBeforeHours());
    }

    @Test
    void unorderedInputProducesSortedImmutableDetails() {
        var prices = f.nights();
        var draft = f.factory.create(f.user, f.property, f.room, f.rate, f.command(),
                List.of(prices.get(2), prices.get(0), prices.get(1)), f.now);
        assertEquals(f.in, draft.details().getFirst().getStayDate());
        assertThrows(UnsupportedOperationException.class, () -> draft.details().clear());
    }

    @Test
    void missingDuplicateAndCheckoutInsteadOfStayNightAreRejected() {
        var prices = f.nights();
        for (var invalid : List.of(List.of(prices.get(0), prices.get(1)),
                List.of(prices.get(0), prices.get(0), prices.get(2)),
                List.of(prices.get(0), prices.get(2), new BookingNightPrice(f.in.plusDays(3), BigDecimal.ONE)))) {
            assertThrows(InvalidRequestException.class,
                    () -> f.factory.create(f.user, f.property, f.room, f.rate, f.command(), invalid, f.now));
        }
    }

    @Test
    void wholeVndAndFifteenDigitStorageLimitAreExplicit() {
        for (String money : List.of("-1", "1.5", "1000000000000000")) {
            assertThrows(InvalidRequestException.class, () -> new BookingNightPrice(f.in, new BigDecimal(money)));
        }
        assertEquals(new BigDecimal("1"), new BookingNightPrice(f.in, new BigDecimal("1.00")).pricePerNight());
        var prices = List.of(new BookingNightPrice(f.in, new BigDecimal("999999999999999")),
                new BookingNightPrice(f.in.plusDays(1), BigDecimal.ZERO),
                new BookingNightPrice(f.in.plusDays(2), BigDecimal.ZERO));
        assertThrows(InvalidRequestException.class,
                () -> f.factory.create(f.user, f.property, f.room, f.rate, f.command(), prices, f.now));
        var command = f.validator.validate(f.request(f.in, f.in.plusDays(3), 1, 1, 0, null), "max-money");
        assertEquals(new BigDecimal("999999999999999"),
                f.factory.create(f.user, f.property, f.room, f.rate, command, prices, f.now).booking().getTotalPrice());
    }

    @Test
    void draftLeavesCouponPricingToLockedPromotionTransaction() {
        var command = f.validator.validate(f.request(f.in, f.in.plusDays(3), 2, 4, 2, "SALE"), "key");
        var draft = f.factory.create(f.user,f.property,f.room,f.rate,command,f.nights(),f.now);
        assertEquals(BigDecimal.ZERO,draft.booking().getDiscountAmount());
        assertEquals(draft.booking().getOriginalPrice(),draft.booking().getTotalPrice());
    }

    @Test
    void catalogRelationshipAndInactiveStatesCannotBuildNewDraft() {
        f.room.setProperty(new Property());
        assertThrows(InvalidRequestException.class, f::draft);
        f.room.setProperty(f.property);
        f.property.setStatus(Property.PropertyStatus.INACTIVE);
        assertThrows(InvalidRequestException.class, f::draft);
        f.property.setStatus(Property.PropertyStatus.ACTIVE);
        f.partner.setStatus(Partner.PartnerStatus.SUSPENDED);
        assertThrows(InvalidRequestException.class, f::draft);
        f.partner.setStatus(Partner.PartnerStatus.ACTIVE);
        f.room.setStatus(RoomType.RoomStatus.INACTIVE);
        assertThrows(InvalidRequestException.class, f::draft);
        f.room.setStatus(RoomType.RoomStatus.ACTIVE);
        f.rate.setStatus(RatePlan.RateStatus.INACTIVE);
        assertThrows(InvalidRequestException.class, f::draft);
        f.rate.setStatus(RatePlan.RateStatus.ACTIVE);
        f.policy.setStatus(CancellationPolicy.PolicyStatus.INACTIVE);
        assertThrows(InvalidRequestException.class, f::draft);
        f.policy.setStatus(CancellationPolicy.PolicyStatus.ACTIVE);
        f.user.setStatus(vn.staynest.feature.user.User.UserStatus.LOCKED);
        assertThrows(InvalidRequestException.class, f::draft);
        f.user.setStatus(vn.staynest.feature.user.User.UserStatus.ACTIVE);
        var wrongRoom = new RoomType();
        wrongRoom.setId(21L);
        f.rate.setRoomType(wrongRoom);
        assertThrows(InvalidRequestException.class, f::draft);
    }

    @Test
    void capacityUsesSeparateAdultAndChildLimits() {
        f.room.setMaxAdults(1);
        assertThrows(InvalidRequestException.class, f::draft);
        f.room.setMaxAdults(2);
        f.room.setMaxChildren(0);
        assertThrows(InvalidRequestException.class, f::draft);
    }

    @Test
    void cutoffIsRecheckedAtDraftTimeAfterPotentialLockWait() {
        LocalDate day = LocalDate.of(2026, 10, 29);
        var request = f.request(day, day.plusDays(1), 1, 1, 0, null);
        var command = f.validator.validate(request, "key");
        assertThrows(InvalidRequestException.class, () -> f.factory.create(f.user, f.property, f.room, f.rate, command,
                List.of(new BookingNightPrice(day, BigDecimal.ONE)), Instant.parse("2026-10-29T07:00:00Z")));
    }

    @Test
    void forgedClockSnapshotsDoNotOverrideServerTimeConvention() {
        var valid = f.command();
        var bad = new BookingCommand(valid.request(), valid.checkInAt().plusSeconds(1), valid.checkOutAt(),
                valid.idempotencyKey(), valid.requestHash());
        assertThrows(InvalidRequestException.class,
                () -> f.factory.create(f.user, f.property, f.room, f.rate, bad, f.nights(), f.now));
    }
}
