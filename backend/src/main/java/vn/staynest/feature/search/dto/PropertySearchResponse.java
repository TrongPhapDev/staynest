package vn.staynest.feature.search.dto;

import java.math.BigDecimal;

   
                                                                               
                
   
public record PropertySearchResponse(Long id, String name, String primaryImageUrl, Byte starRating,
                BigDecimal reviewRating, Long reviewCount, Long roomTypeId, Long ratePlanId, int quantity,
                int nights, BigDecimal totalPrice, String currency, int minRoomsAvailable, boolean primaryImageAi) {
    public PropertySearchResponse(Long id, String name, String primaryImageUrl, Byte starRating,
            BigDecimal reviewRating, Long reviewCount, Long roomTypeId, Long ratePlanId, int quantity,
            int nights, BigDecimal totalPrice, String currency, int minRoomsAvailable) {
        this(id, name, primaryImageUrl, starRating, reviewRating, reviewCount, roomTypeId, ratePlanId,
                quantity, nights, totalPrice, currency, minRoomsAvailable, false);
    }
}
