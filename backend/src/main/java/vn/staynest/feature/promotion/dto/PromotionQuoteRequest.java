package vn.staynest.feature.promotion.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record PromotionQuoteRequest(
        @NotBlank @Size(max = 50) String code,
        @NotNull @PositiveOrZero @Digits(integer = 15, fraction = 0) BigDecimal originalPrice) {
    public PromotionQuoteRequest {
        if (code != null) code = code.strip().toUpperCase(java.util.Locale.ROOT);
    }

    @com.fasterxml.jackson.annotation.JsonAnySetter
    public void reject(String key, Object value) {
        throw new IllegalArgumentException("Trường không được hỗ trợ: " + key);
    }
}
