package vn.staynest.feature.search.dto;

import java.math.BigDecimal;

   
                                                                               
                
   
public record PropertySearchResponse(Long id, String name, String primaryImageUrl, Byte starRating,
                BigDecimal reviewRating, Long reviewCount, Long roomTypeId, Long ratePlanId, int quantity,
                int nights, BigDecimal totalPrice, String currency, int minRoomsAvailable) {
}
