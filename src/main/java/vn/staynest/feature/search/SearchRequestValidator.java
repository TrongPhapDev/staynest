package vn.staynest.feature.search;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import jakarta.validation.Validator;
import org.springframework.stereotype.Component;
import vn.staynest.exception.InvalidRequestException;
import vn.staynest.feature.search.dto.PropertySearchRequest;

@Component
public class SearchRequestValidator {
    private final Validator validator;
    private final Clock clock;

    public SearchRequestValidator(Validator validator, Clock clock) {
        this.validator = validator;
        this.clock = clock;
    }

    public SearchCriteria validate(PropertySearchRequest request) {
        if (request == null || !validator.validate(request).isEmpty()) {
            throw new InvalidRequestException("Yêu cầu tìm phòng không hợp lệ");
        }
        LocalDate today = LocalDate.now(clock.withZone(ZoneId.of("Asia/Ho_Chi_Minh")));
        long nights = ChronoUnit.DAYS.between(request.checkIn(), request.checkOut());
        if (request.checkIn().isBefore(today) || request.checkIn().isAfter(today.plusDays(365))
                || nights < 1 || nights > 30) {
            throw new InvalidRequestException("Check-in từ hôm nay đến 365 ngày tới; lưu trú từ 1 đến 30 đêm");
        }
        if (request.minTotalPrice() != null && request.maxTotalPrice() != null
                && request.minTotalPrice().compareTo(request.maxTotalPrice()) > 0) {
            throw new InvalidRequestException("Giá tối thiểu không được lớn hơn giá tối đa");
        }
        SearchCriteria.Sort sort = switch (request.sort() == null ? "totalPrice,asc" : request.sort()) {
            case "totalPrice,asc" -> SearchCriteria.Sort.TOTAL_PRICE_ASC;
            case "reviewRating,desc" -> SearchCriteria.Sort.REVIEW_RATING_DESC;
            default -> throw new InvalidRequestException("Sort chỉ hỗ trợ totalPrice,asc hoặc reviewRating,desc");
        };
        return new SearchCriteria(request.city().trim(), request.checkIn(), request.checkOut(), request.adults(),
                request.children() == null ? 0 : request.children(), request.rooms(), (int) nights,
                request.propertyType(),
                request.starRating(), request.minTotalPrice(), request.maxTotalPrice(),
                request.page() == null ? 0 : request.page(),
                request.size() == null ? 10 : request.size(), sort);
    }
}
