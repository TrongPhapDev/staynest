package vn.staynest.feature.stats;

import java.time.*;
import vn.staynest.exception.InvalidRequestException;

   
                                                                          
                                      
   
public record AdminStatsQuery(Instant from, Instant to) {
    private static final Instant MIN = Instant.parse("1000-01-01T00:00:00Z");
    private static final Instant MAX = Instant.parse("9999-12-31T23:59:59.999999Z");

    public AdminStatsQuery {
        if (from == null || to == null || !from.isBefore(to) || from.isBefore(MIN) || to.isAfter(MAX)
                || from.getNano() % 1000 != 0 || to.getNano() % 1000 != 0
                || Duration.between(from, to).compareTo(Duration.ofDays(366)) > 0) {
            throw new InvalidRequestException(
                    "Khoảng thống kê cần from < to, tối đa 366 ngày, độ chính xác microsecond và trong giới hạn DATETIME");
        }
    }

    public static AdminStatsQuery parse(String from, String to) {
        try {
            return new AdminStatsQuery(Instant.parse(from), Instant.parse(to));
        } catch (DateTimeException | NullPointerException ex) {
            throw new InvalidRequestException("from/to phải là ISO-8601 có múi giờ, ví dụ 2026-10-01T00:00:00Z");
        }
    }
}
