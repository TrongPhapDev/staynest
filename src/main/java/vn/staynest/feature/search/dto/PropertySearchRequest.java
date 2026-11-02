package vn.staynest.feature.search.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import jakarta.validation.constraints.*;
import org.springframework.format.annotation.DateTimeFormat;
import vn.staynest.feature.property.Property.PropertyType;

   
                                                                           
                          
   
public record PropertySearchRequest(
                @NotBlank @Size(max = 100) String city,
                @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate checkIn,
                @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate checkOut,
                @NotNull @Min(1) Integer adults,
                @Min(0) Integer children,
                @NotNull @Min(1) @Max(10) Integer rooms,
                PropertyType propertyType,
                @Min(1) @Max(5) Integer starRating,
                @DecimalMin("0") @Digits(integer = 18, fraction = 0) BigDecimal minTotalPrice,
                @DecimalMin("0") @Digits(integer = 18, fraction = 0) BigDecimal maxTotalPrice,
                @Min(0) Integer page,
                @Min(1) @Max(50) Integer size,
                String sort) {
}
