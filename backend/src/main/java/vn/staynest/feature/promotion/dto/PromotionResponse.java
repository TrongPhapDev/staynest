package vn.staynest.feature.promotion.dto;

import vn.staynest.feature.promotion.Promotion;

import java.math.BigDecimal;
import java.time.*;

public record PromotionResponse(
        Long id,
        String code,
        String type,
        BigDecimal value,
        BigDecimal maxDiscountAmount,
        LocalDate validFrom,
        LocalDate validTo,
        Integer usageLimit,
        int usedCount,
        String status,
        Instant createdAt,
        Instant updatedAt,BigDecimal minBookingAmount) {
    public static PromotionResponse from(Promotion p) {
        return new PromotionResponse(
                p.getId(),
                p.getCode(),
                p.getType().name(),
                p.getValue(),
                p.getMaxDiscountAmount(),
                p.getValidFrom(),
                p.getValidTo(),
                p.getUsageLimit(),
                p.getUsedCount(),
                p.getStatus().name(),
                p.getCreatedAt(),
                p.getUpdatedAt(),p.getMinBookingAmount());
    }
}
