package vn.staynest.feature.promotion.dto;

import jakarta.validation.constraints.*;

import vn.staynest.feature.promotion.Promotion;

import java.math.BigDecimal;
import java.time.LocalDate;

public record PromotionRequest(
        @NotBlank @Pattern(regexp = "[A-Z0-9_-]{1,50}") String code,
        @NotNull Promotion.Type type,
        @NotNull @DecimalMin(value = "0", inclusive = false) @Digits(integer = 13, fraction = 2)
                BigDecimal value,
        @PositiveOrZero @Digits(integer = 15, fraction = 0) BigDecimal maxDiscountAmount,
        @NotNull LocalDate validFrom,
        @NotNull LocalDate validTo,
        @Positive Integer usageLimit,
        @NotNull Promotion.Status status,
        @PositiveOrZero @Digits(integer=15,fraction=0) BigDecimal minBookingAmount) {
    public PromotionRequest(String code,Promotion.Type type,BigDecimal value,BigDecimal maxDiscountAmount,LocalDate validFrom,LocalDate validTo,Integer usageLimit,Promotion.Status status){
        this(code,type,value,maxDiscountAmount,validFrom,validTo,usageLimit,status,BigDecimal.ZERO);
    }
    public PromotionRequest {
        if (code != null) code = code.strip().toUpperCase(java.util.Locale.ROOT);
    }

    @com.fasterxml.jackson.annotation.JsonAnySetter
    public void reject(String key, Object value) {
        throw new IllegalArgumentException("Trường không được hỗ trợ: " + key);
    }
}
