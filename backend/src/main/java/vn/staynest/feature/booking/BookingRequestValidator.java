package vn.staynest.feature.booking;

import jakarta.validation.Validator;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.Locale;
import org.springframework.stereotype.Component;
import vn.staynest.exception.InvalidRequestException;
import vn.staynest.feature.booking.dto.BookingCommand;
import vn.staynest.feature.booking.dto.CreateBookingRequest;

@Component
class BookingRequestValidator {
    public static final ZoneId STAY_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private final Validator validator;
    private final Clock clock;

    public BookingRequestValidator(Validator validator, Clock clock) {
        this.validator = validator;
        this.clock = clock;
    }

    public BookingCommand validate(CreateBookingRequest input, String key) {
        var command = normalize(input, key);
        validateStay(command.request().checkInDate(), command.request().checkOutDate(), clock.instant());
        return command;
    }

    public BookingCommand normalize(CreateBookingRequest input, String key) {
        if (input == null) {
            throw invalid("Dữ liệu đặt phòng không hợp lệ");
        }
        if (key == null || !key.matches("[\\x21-\\x7E]{1,64}")) {
            throw invalid("Idempotency-Key bắt buộc, dài 1–64 ký tự ASCII hiển thị, không có khoảng trắng");
        }
        String code = input.promotionCode() == null ? null : input.promotionCode().trim().toUpperCase(Locale.ROOT);
        if (code != null && code.isEmpty()) {
            code = null;
        }
        var request = new CreateBookingRequest(input.propertyId(), input.roomTypeId(), input.ratePlanId(),
                input.quantity(),
                input.adults(), input.children() == null ? 0 : input.children(), input.checkInDate(),
                input.checkOutDate(),
                trim(input.contactName()), trim(input.contactEmail()), trim(input.contactPhone()), code);

        if (!validator.validate(request).isEmpty()) {
            throw invalid("Dữ liệu đặt phòng sau chuẩn hóa không hợp lệ");
        }
        Instant checkInAt = request.checkInDate().atTime(14, 0).atZone(STAY_ZONE).toInstant();
        Instant checkOutAt = request.checkOutDate().atTime(12, 0).atZone(STAY_ZONE).toInstant();
        long nights = ChronoUnit.DAYS.between(request.checkInDate(), request.checkOutDate());
        if (nights < 1 || nights > 30) {
            throw invalid("Lưu trú phải từ 1 đến 30 đêm");
        }
        return new BookingCommand(request, checkInAt, checkOutAt, key, hash(request));
    }

    public static void validateStay(LocalDate in, LocalDate out, Instant now) {
        LocalDate today = now.atZone(STAY_ZONE).toLocalDate();
        long nights = ChronoUnit.DAYS.between(in, out);
        if (in.isBefore(today) || in.isAfter(today.plusDays(365)) || nights < 1 || nights > 30
                || !now.isBefore(in.atTime(14, 0).atZone(STAY_ZONE).toInstant())) {
            throw invalid(
                    "Lưu trú 1–30 đêm, check-in trong 365 ngày tới; đặt trong ngày phải trước 14:00 giờ Việt Nam");
        }
    }

    private static String hash(CreateBookingRequest request) {
        try {
            var buffer = new ByteArrayOutputStream();
            try (var data = new DataOutputStream(buffer)) {

                for (Object field : new Object[] { "staynest-booking-v1", request.propertyId(), request.roomTypeId(),
                        request.ratePlanId(),
                        request.quantity(), request.adults(), request.children(), request.checkInDate(),
                        request.checkOutDate(),
                        request.contactName(), request.contactEmail(), request.contactPhone(),
                        request.promotionCode() }) {
                    if (field == null) {
                        data.writeInt(-1);
                    } else {
                        byte[] bytes = field.toString().getBytes(StandardCharsets.UTF_8);
                        data.writeInt(bytes.length);
                        data.write(bytes);
                    }
                }
            }
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(buffer.toByteArray()));
        } catch (java.io.IOException | java.security.NoSuchAlgorithmException ex) {
            throw new IllegalStateException("Cannot hash booking intent", ex);
        }
    }

    private static InvalidRequestException invalid(String message) {
        return new InvalidRequestException(message);
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }
}
