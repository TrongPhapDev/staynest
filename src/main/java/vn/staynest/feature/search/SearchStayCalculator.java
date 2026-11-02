package vn.staynest.feature.search;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.stereotype.Component;
import vn.staynest.feature.availability.RoomAvailability;
import vn.staynest.feature.cancellationpolicy.CancellationPolicy.PolicyStatus;
import vn.staynest.feature.partner.Partner.PartnerStatus;
import vn.staynest.feature.property.Property.PropertyStatus;
import vn.staynest.feature.rateplan.RatePlan;
import vn.staynest.feature.rateplan.RatePlan.RateStatus;
import vn.staynest.feature.rateplan.RatePriceCalculator;
import vn.staynest.feature.roomtype.RoomType;
import vn.staynest.feature.roomtype.RoomType.RoomStatus;

   
                                                                          
                        
   
@Component
public class SearchStayCalculator {
    public Optional<StayQuote> evaluate(SearchCriteria criteria, RoomType room, RatePlan rate,
            List<RoomAvailability> calendar) {
        Objects.requireNonNull(criteria);
        Objects.requireNonNull(room);
        Objects.requireNonNull(rate);
        Objects.requireNonNull(calendar);
        var property = room.getProperty();
        if (room.getId() == null || property == null || property.getId() == null || property.getPartner() == null
                || rate.getId() == null || rate.getRoomType() == null
                || !room.getId().equals(rate.getRoomType().getId())
                || room.getStatus() != RoomStatus.ACTIVE || property.getStatus() != PropertyStatus.ACTIVE
                || property.getPartner().getStatus() != PartnerStatus.ACTIVE || rate.getStatus() != RateStatus.ACTIVE
                || rate.getCancellationPolicy() == null
                || rate.getCancellationPolicy().getStatus() != PolicyStatus.ACTIVE
                || criteria.adults() > (long) criteria.rooms() * room.getMaxAdults()
                || criteria.children() > (long) criteria.rooms() * room.getMaxChildren()) {
            return Optional.empty();
        }
                                                                                 
                    
        var byDay = new HashMap<LocalDate, RoomAvailability>();
        for (var row : calendar) {
            if (row == null || row.getRoomType() == null || !room.getId().equals(row.getRoomType().getId())) {
                throw new IllegalArgumentException("Calendar contains a different room");
            }
            LocalDate day = Objects.requireNonNull(row.getStayDate());
            if (day.isBefore(criteria.checkIn()) || !day.isBefore(criteria.checkOut())) {
                continue;
            }
            if (byDay.putIfAbsent(day, row) != null) {
                throw new IllegalArgumentException("Duplicate room/date in calendar");
            }
        }
        BigDecimal total = BigDecimal.ZERO;
        int minimum = Integer.MAX_VALUE;
        for (LocalDate day = criteria.checkIn(); day.isBefore(criteria.checkOut()); day = day.plusDays(1)) {
            var row = byDay.get(day);
            if (row == null || row.getRoomsAvailable() < criteria.rooms()) {
                return Optional.empty();
            }
            if (row.getTotalRooms() < row.getRoomsAvailable()) {
                throw new IllegalArgumentException("Invalid stored inventory");
            }
            BigDecimal price = row.getPriceOverride() == null ? room.getBasePrice() : row.getPriceOverride();
                                                                                           
            total = total.add(RatePriceCalculator.calculateNightly(price, rate.getPriceModifierPercent())
                    .multiply(BigDecimal.valueOf(criteria.rooms())));
            minimum = Math.min(minimum, row.getRoomsAvailable());
        }
        return Optional.of(new StayQuote(property.getId(), room.getId(), rate.getId(), criteria.rooms(),
                criteria.nights(), total, "VND", minimum));
    }
}
