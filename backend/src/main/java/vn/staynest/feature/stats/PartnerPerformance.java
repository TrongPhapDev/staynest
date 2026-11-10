package vn.staynest.feature.stats;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Path;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.staynest.exception.InvalidRequestException;
import vn.staynest.feature.availability.RoomAvailability;
import vn.staynest.feature.booking.Booking;
import vn.staynest.feature.booking.Booking.BookingStatus;
import vn.staynest.feature.booking.BookingDetail;
import vn.staynest.feature.payment.Payment;
import vn.staynest.feature.property.PropertyService;
import vn.staynest.feature.roomtype.RoomType;

@Service
public class PartnerPerformance {
    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final List<BookingStatus> SALES_STATUSES = List.of(
            BookingStatus.CONFIRMED, BookingStatus.CHECKED_IN, BookingStatus.COMPLETED, BookingStatus.NO_SHOW);

    private final PropertyService properties;
    private final EntityManager entityManager;
    private final Clock clock;

    public PartnerPerformance(PropertyService properties, EntityManager entityManager, Clock clock) {
        this.properties = properties;
        this.entityManager = entityManager;
        this.clock = clock;
    }

    public record Day(LocalDate date, long bookings, BigDecimal sales, Long capacity, long held) {}
    public record Report(String propertyName, LocalDate today, long roomTypes, Long capacityToday,
                         long arrivalsToday, long departuresToday, long roomNights, BigDecimal sales,
                         BigDecimal received, BigDecimal averageNight, Map<BookingStatus, Long> statuses,
                         List<Day> days) {}
    private record BookingDay(LocalDate date, long bookings, BigDecimal sales) {}
    private record Inventory(long capacity, long held) {}

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Report report(long propertyId, LocalDate from, LocalDate to) {
        if (to.isBefore(from) || to.isAfter(from.plusDays(89))) {
            throw new InvalidRequestException("Khoảng báo cáo phải từ 1 đến 90 ngày");
        }
        var property = properties.getOwnedByPartner(propertyId);
        LocalDate today = LocalDate.now(clock.withZone(VIETNAM));
        Map<BookingStatus, Long> statuses = new LinkedHashMap<>();
        Map<LocalDate, BookingDay> bookingDays = new LinkedHashMap<>();
        BigDecimal sales = BigDecimal.ZERO;
        for (Tuple row : bookingRows(propertyId, from, to)) {
            LocalDate date = row.get(0, LocalDate.class);
            BookingStatus status = row.get(1, BookingStatus.class);
            long count = row.get(2, Long.class);
            BigDecimal amount = SALES_STATUSES.contains(status) ? row.get(3, BigDecimal.class) : BigDecimal.ZERO;
            statuses.merge(status, count, Long::sum);
            BookingDay previous = bookingDays.getOrDefault(date, new BookingDay(date, 0, BigDecimal.ZERO));
            bookingDays.put(date, new BookingDay(date, previous.bookings() + count, previous.sales().add(amount)));
            sales = sales.add(amount);
        }
        var inventory = inventory(propertyId, from, to, today);
        var days = from.datesUntil(to.plusDays(1)).map(date -> {
            BookingDay booked = bookingDays.getOrDefault(date, new BookingDay(date, 0, BigDecimal.ZERO));
            Inventory rooms = inventory.get(date);
            return new Day(date, booked.bookings(), booked.sales(), rooms == null ? null : rooms.capacity(),
                    rooms == null ? 0 : rooms.held());
        }).toList();
        long nights = roomNights(propertyId, from, to);
        return new Report(property.name(), today, activeRoomTypes(propertyId),
                inventory.containsKey(today) ? inventory.get(today).capacity() : null,
                operations(propertyId, today, "checkInDate", BookingStatus.CONFIRMED),
                operations(propertyId, today, "checkOutDate", BookingStatus.CHECKED_IN),
                nights, sales, received(propertyId, from, to),
                nights == 0 ? null : sales.divide(BigDecimal.valueOf(nights), 0, RoundingMode.HALF_UP),
                statuses, days);
    }

    private List<Tuple> bookingRows(long propertyId, LocalDate from, LocalDate to) {
        var cb = entityManager.getCriteriaBuilder();
        var query = cb.createTupleQuery();
        var booking = query.from(Booking.class);
        Path<Instant> created = booking.get("createdAt");
        var day = cb.function("date", LocalDate.class, cb.function("convert_tz", java.sql.Timestamp.class,
                created, cb.literal("+00:00"), cb.literal("+07:00")));
        Path<BookingStatus> status = booking.get("status");
        query.multiselect(day, status, cb.count(booking), cb.sum(booking.<BigDecimal>get("totalPrice")))
                .where(cb.equal(booking.get("property").get("id"), propertyId), between(cb, created, from, to))
                .groupBy(day, status);
        return entityManager.createQuery(query).getResultList();
    }

    private Map<LocalDate, Inventory> inventory(long propertyId, LocalDate from, LocalDate to, LocalDate today) {
        var cb = entityManager.getCriteriaBuilder();
        var query = cb.createTupleQuery();
        var roomDay = query.from(RoomAvailability.class);
        var room = roomDay.join("roomType");
        Path<LocalDate> date = roomDay.get("stayDate");
        query.multiselect(date, cb.sumAsLong(roomDay.get("totalRooms")), cb.sumAsLong(roomDay.get("roomsAvailable")))
                .where(cb.equal(room.get("property").get("id"), propertyId),
                        cb.equal(room.get("status"), RoomType.RoomStatus.ACTIVE),
                        cb.or(cb.between(date, from, to), cb.equal(date, today)))
                .groupBy(date);
        Map<LocalDate, Inventory> result = new LinkedHashMap<>();
        for (Tuple row : entityManager.createQuery(query).getResultList()) {
            long capacity = row.get(1, Long.class);
            result.put(row.get(0, LocalDate.class), new Inventory(capacity, capacity - row.get(2, Long.class)));
        }
        return result;
    }

    private long roomNights(long propertyId, LocalDate from, LocalDate to) {
        var cb = entityManager.getCriteriaBuilder();
        var query = cb.createQuery(Long.class);
        var detail = query.from(BookingDetail.class);
        var booking = detail.join("booking");
        query.select(cb.coalesce(cb.sumAsLong(detail.get("quantity")), 0L))
                .where(cb.equal(booking.get("property").get("id"), propertyId), booking.get("status").in(SALES_STATUSES),
                        between(cb, booking.get("createdAt"), from, to));
        return entityManager.createQuery(query).getSingleResult();
    }

    private BigDecimal received(long propertyId, LocalDate from, LocalDate to) {
        var cb = entityManager.getCriteriaBuilder();
        var query = cb.createQuery(BigDecimal.class);
        var payment = query.from(Payment.class);
        var booking = payment.join("booking");
        query.select(cb.coalesce(cb.sum(payment.<BigDecimal>get("amount")), BigDecimal.ZERO))
                .where(cb.equal(booking.get("property").get("id"), propertyId),
                        cb.equal(booking.get("confirmedPaymentId"), payment.get("id")),
                        between(cb, payment.get("paidAt"), from, to));
        return entityManager.createQuery(query).getSingleResult();
    }

    private long operations(long propertyId, LocalDate date, String dateField, BookingStatus status) {
        var cb = entityManager.getCriteriaBuilder();
        var query = cb.createQuery(Long.class);
        var booking = query.from(Booking.class);
        query.select(cb.count(booking)).where(cb.equal(booking.get("property").get("id"), propertyId),
                cb.equal(booking.get(dateField), date), cb.equal(booking.get("status"), status));
        return entityManager.createQuery(query).getSingleResult();
    }

    private long activeRoomTypes(long propertyId) {
        var cb = entityManager.getCriteriaBuilder();
        var query = cb.createQuery(Long.class);
        var room = query.from(RoomType.class);
        query.select(cb.count(room)).where(cb.equal(room.get("property").get("id"), propertyId),
                cb.equal(room.get("status"), RoomType.RoomStatus.ACTIVE));
        return entityManager.createQuery(query).getSingleResult();
    }

    private jakarta.persistence.criteria.Predicate between(CriteriaBuilder cb, Expression<Instant> timestamp,
                                                            LocalDate from, LocalDate to) {
        return cb.and(cb.greaterThanOrEqualTo(timestamp, from.atStartOfDay(VIETNAM).toInstant()),
                cb.lessThan(timestamp, to.plusDays(1).atStartOfDay(VIETNAM).toInstant()));
    }
}
