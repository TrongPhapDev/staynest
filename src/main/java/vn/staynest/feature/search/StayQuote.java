package vn.staynest.feature.search;

import java.math.BigDecimal;

                                                                                                   
public record StayQuote(Long propertyId, Long roomTypeId, Long ratePlanId, int quantity, int nights,
        BigDecimal totalPrice, String currency, int minRoomsAvailable) {
}
