package vn.staynest.feature.search;

import java.math.BigDecimal;
import java.time.LocalDate;
import vn.staynest.feature.property.Property.PropertyType;

                                                                      
public record SearchCriteria(String city, LocalDate checkIn, LocalDate checkOut, int adults, int children,
        int rooms, int nights, PropertyType propertyType, Integer starRating, BigDecimal minTotalPrice,
        BigDecimal maxTotalPrice, int page, int size, Sort sort) {
    public enum Sort {
        TOTAL_PRICE_ASC, REVIEW_RATING_DESC
    }
}
