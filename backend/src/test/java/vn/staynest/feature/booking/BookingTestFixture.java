package vn.staynest.feature.booking;
import vn.staynest.feature.booking.dto.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import jakarta.validation.Validation;
import vn.staynest.feature.booking.dto.CreateBookingRequest;
import vn.staynest.feature.user.User;
import vn.staynest.feature.partneraccount.Partner;
import vn.staynest.feature.property.Property;
import vn.staynest.feature.roomtype.RoomType;
import vn.staynest.feature.rateplan.RatePlan;
import vn.staynest.feature.cancellationpolicy.CancellationPolicy;

class BookingTestFixture implements AutoCloseable {
    final Instant now = Instant.parse("2026-10-29T06:00:00Z");
    final LocalDate in = LocalDate.of(2026, 11, 1);
    final jakarta.validation.ValidatorFactory validation = Validation.buildDefaultValidatorFactory();
    final BookingRequestValidator validator = new BookingRequestValidator(validation.getValidator(),
            Clock.fixed(now, ZoneOffset.UTC));
    final BookingDraftFactory factory = new BookingDraftFactory();
    final User user = new User();
    final Partner partner = new Partner();
    final Property property = new Property();
    final RoomType room = new RoomType();
    final RatePlan rate = new RatePlan();
    final CancellationPolicy policy = new CancellationPolicy();

    BookingTestFixture() {
        user.setId(1L);
        user.setStatus(User.UserStatus.ACTIVE);
        partner.setStatus(Partner.PartnerStatus.ACTIVE);
        property.setId(10L);
        property.setPartner(partner);
        property.setStatus(Property.PropertyStatus.ACTIVE);
        room.setId(20L);
        room.setProperty(property);
        room.setStatus(RoomType.RoomStatus.ACTIVE);
        room.setMaxAdults(2);
        room.setMaxChildren(1);
        rate.setId(30L);
        rate.setRoomType(room);
        rate.setStatus(RatePlan.RateStatus.ACTIVE);
        rate.setRefundable(true);
        rate.setCancellationPolicy(policy);
        policy.setName("Free cancellation 24h");
        policy.setFreeCancelBeforeHours(24);
        policy.setPenaltyPercent(new BigDecimal("20.50"));
        policy.setStatus(CancellationPolicy.PolicyStatus.ACTIVE);
    }

    CreateBookingRequest request() {
        return request(in, in.plusDays(3), 2, 4, 2, null);
    }

    CreateBookingRequest request(LocalDate start, LocalDate end, Integer quantity, Integer adults, Integer children,
            String code) {
        return new CreateBookingRequest(10L, 20L, 30L, quantity, adults, children, start, end, "Guest",
                "guest@example.com", "0901234567", code);
    }

    BookingCommand command() {
        return validator.validate(request(), "book-key");
    }

    List<BookingNightPrice> nights() {
        return List.of(new BookingNightPrice(in, new BigDecimal("450000")),
                new BookingNightPrice(in.plusDays(1), new BigDecimal("540000")),
                new BookingNightPrice(in.plusDays(2), new BigDecimal("360000")));
    }

    BookingDraft draft() {
        return factory.create(user, property, room, rate, command(), nights(), now);
    }

    @Override
    public void close() {
        validation.close();
    }
}
