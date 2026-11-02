package vn.staynest.feature.booking.dto;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import vn.staynest.feature.booking.*;

public record BookingResponse(Long id, Long propertyId, LocalDate checkInDate, LocalDate checkOutDate,
                Instant checkInAt, Instant checkOutAt, int adults, int children, String contactName,
                String contactEmail,
                String contactPhone, BigDecimal originalPrice, BigDecimal discountAmount, BigDecimal totalPrice,
                String currency, String status, Instant expiresAt, List<Night> details, Policy policySnapshot) {
        public record Night(Long roomTypeId, Long ratePlanId, LocalDate stayDate, int quantity,
                        BigDecimal pricePerNight) {
        }

        public record Policy(String policyName, int freeCancelBeforeHours, Instant freeCancelDeadlineAt,
                        BigDecimal penaltyPercent, boolean isRefundable) {
        }

        public static BookingResponse from(Booking root, List<BookingDetail> details, BookingPolicySnapshot policy) {
                return new BookingResponse(root.getId(), root.getProperty().getId(), root.getCheckInDate(),
                                root.getCheckOutDate(),
                                root.getCheckInAt(), root.getCheckOutAt(), root.getAdults(), root.getChildren(),
                                root.getContactName(),
                                root.getContactEmail(), root.getContactPhone(), root.getOriginalPrice(),
                                root.getDiscountAmount(), root.getTotalPrice(),
                                root.getCurrency(), root.getStatus().name(), root.getExpiresAt(),
                                details.stream().map(row -> new Night(
                                                row.getRoomType().getId(), row.getRatePlan().getId(), row.getStayDate(),
                                                row.getQuantity(), row.getPricePerNight())).toList(),
                                new Policy(policy.getPolicyName(), policy.getFreeCancelBeforeHours(),
                                                policy.getFreeCancelDeadlineAt(), policy.getPenaltyPercent(),
                                                policy.isRefundable()));
        }
}
