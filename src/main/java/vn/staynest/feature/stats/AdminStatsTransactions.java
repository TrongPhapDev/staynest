package vn.staynest.feature.stats;

import java.time.Clock;
import java.time.temporal.ChronoUnit;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import vn.staynest.feature.booking.BookingReadAccess;
import vn.staynest.feature.user.User;

@Service
public class AdminStatsTransactions {
    private final BookingReadAccess access;
    private final AdminStatsRepository queries;
    private final Clock clock;

    public AdminStatsTransactions(BookingReadAccess access, AdminStatsRepository queries, Clock clock) {
        this.access = access;
        this.queries = queries;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true, isolation = Isolation.REPEATABLE_READ, timeout = 10)
    public AdminStatsResponse report(AdminStatsQuery query) {
        var actor = access.actor(false);
        if (actor.getRole() != User.UserRole.ADMIN) {
            throw new AccessDeniedException("Chỉ Admin được xem thống kê");
        }
        return queries.aggregate(query, clock.instant().truncatedTo(ChronoUnit.MICROS));
    }
}
