package vn.staynest.feature.booking;

import java.time.*;
import java.util.List;
import org.junit.jupiter.api.*;
import tools.jackson.databind.json.JsonMapper;
import vn.staynest.exception.InvalidRequestException;
import vn.staynest.feature.booking.dto.CreateBookingRequest;
import static org.junit.jupiter.api.Assertions.*;

class BookingRequestValidatorTest {
    BookingTestFixture f;

    @BeforeEach
    void setup() {
        f = new BookingTestFixture();
    }

    @AfterEach
    void close() {
        f.close();
    }

    @Test
    void snapshotsVietnamCheckInOutAsUtcAndNormalizesContact() {
        var request = new CreateBookingRequest(10L, 20L, 30L, 2, 4, null, f.in, f.in.plusDays(3), " Guest ",
                " guest@example.com ", " 0901234567 ", "  ");
        var command = f.validator.validate(request, "Case-Key");
        assertEquals(Instant.parse("2026-11-01T07:00:00Z"), command.checkInAt());
        assertEquals(Instant.parse("2026-11-04T05:00:00Z"), command.checkOutAt());
        assertEquals(0, command.request().children());
        assertEquals("Guest", command.request().contactName());
        assertEquals("guest@example.com", command.request().contactEmail());
        assertNull(command.request().promotionCode());
        assertEquals("Case-Key", command.idempotencyKey());
        assertTrue(command.requestHash().matches("[a-f0-9]{64}"));
    }

    @Test
    void equivalentNormalizedPayloadHasSameHashIndependentOfKey() {
        var plain = f.request();
        var spaced = new CreateBookingRequest(10L, 20L, 30L, 2, 4, 2, f.in, f.in.plusDays(3), " Guest ",
                " guest@example.com ", "0901234567", "");
        assertEquals(f.validator.validate(plain, "A").requestHash(), f.validator.validate(spaced, "B").requestHash());
    }

    @Test
    void quantityDatesContactsAndPromotionAllAffectHash() {
        String original = f.command().requestHash();
        for (var request : List.of(f.request(f.in, f.in.plusDays(3), 1, 4, 2, null),
                f.request(f.in, f.in.plusDays(2), 2, 4, 2, null),
                f.request(f.in, f.in.plusDays(3), 2, 3, 2, null), f.request(f.in, f.in.plusDays(3), 2, 4, 1, null),
                f.request(f.in, f.in.plusDays(3), 2, 4, 2, "SALE"),
                new CreateBookingRequest(11L, 20L, 30L, 2, 4, 2, f.in, f.in.plusDays(3), "Guest", "guest@example.com",
                        "0901234567", null),
                new CreateBookingRequest(10L, 21L, 30L, 2, 4, 2, f.in, f.in.plusDays(3), "Guest", "guest@example.com",
                        "0901234567", null),
                new CreateBookingRequest(10L, 20L, 31L, 2, 4, 2, f.in, f.in.plusDays(3), "Guest", "guest@example.com",
                        "0901234567", null),
                new CreateBookingRequest(10L, 20L, 30L, 2, 4, 2, f.in, f.in.plusDays(3), "Other", "guest@example.com",
                        "0901234567", null),
                new CreateBookingRequest(10L, 20L, 30L, 2, 4, 2, f.in, f.in.plusDays(3), "Guest", "other@example.com",
                        "0901234567", null),
                new CreateBookingRequest(10L, 20L, 30L, 2, 4, 2, f.in, f.in.plusDays(3), "Guest", "guest@example.com",
                        "0901234568", null))) {
            assertNotEquals(original, f.validator.validate(request, "book-key").requestHash());
        }
    }

    @Test
    void lengthPrefixPreventsDelimiterCollisions() {
        var a = new CreateBookingRequest(10L, 20L, 30L, 1, 1, 0, f.in, f.in.plusDays(1), "Guest", "g@example.com",
                "A|B", "C");
        var b = new CreateBookingRequest(10L, 20L, 30L, 1, 1, 0, f.in, f.in.plusDays(1), "Guest", "g@example.com", "A",
                "B|C");
        assertNotEquals(f.validator.validate(a, "key").requestHash(), f.validator.validate(b, "key").requestHash());
    }

    @Test
    void couponCodeCanonicalizesUppercaseButDoesNotApplyDiscount() {
        var a = f.validator.validate(f.request(f.in, f.in.plusDays(3), 2, 4, 2, " sale "), "key");
        var b = f.validator.validate(f.request(f.in, f.in.plusDays(3), 2, 4, 2, "SALE"), "key");
        assertEquals("SALE", a.request().promotionCode());
        assertEquals(a.requestHash(), b.requestHash());
        assertThrows(InvalidRequestException.class,
                () -> f.validator.validate(f.request(f.in, f.in.plusDays(3), 2, 4, 2, "ß".repeat(26)), "key"));
    }

    @Test
    void keyMustBeVisibleAsciiOneToSixtyFourAndPreservesCase() {
        for (String key : new String[] { null, "", " a", "a ", "a b", "a\nb", "đơn", "x".repeat(65) }) {
            assertThrows(InvalidRequestException.class, () -> f.validator.validate(f.request(), key));
        }
        assertEquals("A", f.validator.validate(f.request(), "A").idempotencyKey());
        assertEquals("a", f.validator.validate(f.request(), "a").idempotencyKey());
        assertEquals(64, f.validator.validate(f.request(), "x".repeat(64)).idempotencyKey().length());
    }

    @Test
    void sameDayBeforeFourteenAllowedButBoundaryAndAfterRejected() {
        LocalDate today = LocalDate.of(2026, 10, 29);
        var request = f.request(today, today.plusDays(1), 1, 1, 0, null);
        assertDoesNotThrow(() -> f.validator.validate(request, "key"));
        for (String instant : List.of("2026-10-29T07:00:00Z", "2026-10-29T07:00:01Z")) {
            var validator = new BookingRequestValidator(f.validation.getValidator(),
                    Clock.fixed(Instant.parse(instant), ZoneOffset.UTC));
            assertThrows(InvalidRequestException.class, () -> validator.validate(request, "key"));
        }
    }

    @Test
    void dateRangeAndHorizonBoundaries() {
        LocalDate today = LocalDate.of(2026, 10, 29);
        assertDoesNotThrow(
                () -> f.validator.validate(f.request(today.plusDays(365), today.plusDays(395), 1, 1, 0, null), "key"));
        for (var request : List.of(f.request(today.minusDays(1), today, 1, 1, 0, null),
                f.request(f.in, f.in, 1, 1, 0, null),
                f.request(f.in, f.in.minusDays(1), 1, 1, 0, null), f.request(f.in, f.in.plusDays(31), 1, 1, 0, null),
                f.request(today.plusDays(366), today.plusDays(367), 1, 1, 0, null))) {
            assertThrows(InvalidRequestException.class, () -> f.validator.validate(request, "key"));
        }
    }

    @Test
    void vietnamMidnightUsesLocalDateRatherThanUtcDate() {
        var validator = new BookingRequestValidator(f.validation.getValidator(),
                Clock.fixed(Instant.parse("2026-10-28T17:01:00Z"), ZoneOffset.UTC));
        assertDoesNotThrow(() -> validator
                .validate(f.request(LocalDate.of(2026, 10, 29), LocalDate.of(2026, 10, 30), 1, 1, 0, null), "key"));
        assertThrows(InvalidRequestException.class, () -> validator
                .validate(f.request(LocalDate.of(2026, 10, 28), LocalDate.of(2026, 10, 29), 1, 1, 0, null), "key"));
    }

    @Test
    void missingBoundsAndInvalidContactFailBeforeHash() {
        assertThrows(InvalidRequestException.class, () -> f.validator.validate(null, "key"));
        for (var request : List.of(f.request(null, f.in, 1, 1, 0, null), f.request(f.in, null, 1, 1, 0, null),
                f.request(f.in, f.in.plusDays(1), null, 1, 0, null), f.request(f.in, f.in.plusDays(1), 0, 1, 0, null),
                f.request(f.in, f.in.plusDays(1), 11, 1, 0, null), f.request(f.in, f.in.plusDays(1), 1, 0, 0, null),
                f.request(f.in, f.in.plusDays(1), 1, 1, -1, null),
                new CreateBookingRequest(0L, 20L, 30L, 1, 1, 0, f.in, f.in.plusDays(1), " ", "bad-email",
                        "x".repeat(31), null))) {
            assertThrows(InvalidRequestException.class, () -> f.validator.validate(request, "key"));
        }
    }

    @Test
    void jsonRejectsServerOwnedAndUnknownFields() {
        var mapper = JsonMapper.builder().build();
        String json = """
                {"propertyId":10,"roomTypeId":20,"ratePlanId":30,"quantity":1,"adults":1,"children":0,
                "checkInDate":"2026-11-01","checkOutDate":"2026-11-02","contactName":"Guest",
                "contactEmail":"guest@example.com","contactPhone":"0901234567"}
                """;
        assertEquals(1, mapper.readValue(json, CreateBookingRequest.class).quantity());
        for (String field : List.of("userId", "totalPrice", "originalPrice", "discountAmount", "status", "expiresAt",
                "requestHash", "unknown")) {
            String bad = json.trim().replaceFirst("}$", ",\"" + field + "\":1}");
            assertThrows(RuntimeException.class, () -> mapper.readValue(bad, CreateBookingRequest.class));
        }
    }
}
