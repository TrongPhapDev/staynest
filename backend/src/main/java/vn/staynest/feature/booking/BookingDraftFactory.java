package vn.staynest.feature.booking;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Component;
import vn.staynest.exception.InvalidRequestException;
import vn.staynest.feature.booking.dto.BookingCommand;
import vn.staynest.feature.booking.dto.BookingDraft;
import vn.staynest.feature.booking.dto.BookingNightPrice;
import vn.staynest.feature.cancellationpolicy.CancellationPolicy;
import vn.staynest.feature.partneraccount.Partner;
import vn.staynest.feature.property.Property;
import vn.staynest.feature.rateplan.RatePlan;
import vn.staynest.feature.roomtype.RoomType;
import vn.staynest.feature.user.User;

@Component
class BookingDraftFactory {
    public BookingDraft create(User actor, Property property, RoomType room, RatePlan rate, BookingCommand command,
            List<BookingNightPrice> prices, Instant now) {
        Objects.requireNonNull(command);
        Objects.requireNonNull(prices);
        Objects.requireNonNull(now);
        now = now.truncatedTo(ChronoUnit.MICROS);
        var request = command.request();
        if (actor == null || actor.getId() == null || actor.getStatus() != User.UserStatus.ACTIVE
                || property == null || property.getId() == null
                || property.getStatus() != Property.PropertyStatus.ACTIVE
                || property.getPartner() == null || property.getPartner().getStatus() != Partner.PartnerStatus.ACTIVE
                || room == null || room.getProperty() == null || !property.getId().equals(room.getProperty().getId())
                || !Objects.equals(request.propertyId(), property.getId())
                || !Objects.equals(request.roomTypeId(), room.getId())
                || room.getStatus() != RoomType.RoomStatus.ACTIVE || rate == null || rate.getRoomType() == null
                || !Objects.equals(request.ratePlanId(), rate.getId())
                || !room.getId().equals(rate.getRoomType().getId())
                || rate.getStatus() != RatePlan.RateStatus.ACTIVE || rate.getCancellationPolicy() == null
                || rate.getCancellationPolicy().getStatus() != CancellationPolicy.PolicyStatus.ACTIVE) {
            throw invalid("Quan hệ hoặc trạng thái dữ liệu đặt phòng không hợp lệ");
        }
        if (request.adults() > (long) request.quantity() * room.getMaxAdults()
                || request.children() > (long) request.quantity() * room.getMaxChildren()) {
            throw invalid("Sức chứa phòng không đủ");
        }
        BookingRequestValidator.validateStay(request.checkInDate(), request.checkOutDate(), now);
        if (!request.checkInDate().atTime(14, 0).atZone(BookingRequestValidator.STAY_ZONE).toInstant()
                .equals(command.checkInAt())
                || !request.checkOutDate().atTime(12, 0).atZone(BookingRequestValidator.STAY_ZONE).toInstant()
                        .equals(command.checkOutAt())) {
            throw invalid("Mốc giờ lưu trú không đúng quy ước");
        }
        int nights = (int) ChronoUnit.DAYS.between(request.checkInDate(), request.checkOutDate());
        if (prices.size() != nights) {
            throw invalid("Phải có giá server tính cho đúng từng đêm");
        }
        var byDay = new HashMap<LocalDate, BookingNightPrice>();
        for (var price : prices) {
            if (price == null || byDay.putIfAbsent(price.stayDate(), price) != null) {
                throw invalid("Ngày giá không hợp lệ hoặc trùng");
            }
        }
        var ordered = new ArrayList<BookingNightPrice>();
        BigDecimal original = BigDecimal.ZERO;
        for (LocalDate day = request.checkInDate(); day.isBefore(request.checkOutDate()); day = day.plusDays(1)) {
            var price = byDay.get(day);
            if (price == null) {
                throw invalid("Thiếu giá một đêm trong kỳ lưu trú");
            }
            ordered.add(price);
            original = original.add(price.pricePerNight().multiply(BigDecimal.valueOf(request.quantity())));
        }
        var booking = Booking.initial(actor, property, command, BookingNightPrice.money(original), now);
        var details = ordered.stream()
                .map(price -> BookingDetail.snapshot(booking, room, rate, request.quantity(), price)).toList();
        return new BookingDraft(booking, details, BookingPolicySnapshot.snapshot(booking, rate, now));
    }

    private static InvalidRequestException invalid(String message) {
        return new InvalidRequestException(message);
    }
}
