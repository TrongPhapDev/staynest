package vn.staynest.feature.booking;

import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.*;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.*;
import vn.staynest.exception.ResourceConflictException;
import vn.staynest.feature.availability.*;
import vn.staynest.feature.promotion.PromotionService;

@Component
public class BookingExpiration {
    private final RoomAvailabilityRepository inventory;
    private final BookingRepository bookings;
    private final EntityManager em;
    private final Clock clock;
    private final PromotionService promotions;

    public BookingExpiration(RoomAvailabilityRepository inventory, BookingRepository bookings, EntityManager em,
            Clock clock, PromotionService promotions) {
        this.inventory = inventory;
        this.bookings = bookings;
        this.em = em;
        this.clock = clock;
        this.promotions = promotions;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void expireLocked(Booking root, List<BookingDetail> lines) {
        terminateLocked(root, lines, false, null);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void cancelPendingLocked(Booking root, List<BookingDetail> lines, String reason) {
        terminateLocked(root, lines, true, reason);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void cancelConfirmedLocked(Booking root, List<BookingDetail> lines, String reason) {
        if (root.getStatus() != Booking.BookingStatus.CONFIRMED || !clock.instant().isBefore(root.getCheckInAt())) {
            throw new ResourceConflictException("Chỉ được hủy CONFIRMED trước giờ check-in");
        }
        var stock = lockStock(root, lines);
        var now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        if (!root.cancelConfirmed(now, reason)) {
            throw new ResourceConflictException("Đã đến giờ check-in, không thể hủy");
        }
        release(root, lines, stock);
    }

    private void terminateLocked(Booking root, List<BookingDetail> lines, boolean cancel, String reason) {
        if (root.getStatus() != Booking.BookingStatus.PENDING) {
            return;
        }
        if (root.getExpiresAt() == null) {
            throw inconsistent();
        }
        if (!cancel && clock.instant().isBefore(root.getExpiresAt())) {
            return;
        }
        var promotion = root.getPromotion() == null ? null : promotions.lockForReturn(root.getPromotion().getId());
        var stock = lockStock(root, lines);

        var now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        boolean changed = root.expireIfDue(now) || (cancel && root.cancelPending(now, reason));
        if (changed) {
            if (promotion != null) {
                promotion.release();
            }
            release(root, lines, stock);
        }
    }

    private List<RoomAvailability> lockStock(Booking root, List<BookingDetail> lines) {
        if (lines.size() != ChronoUnit.DAYS.between(root.getCheckInDate(), root.getCheckOutDate()) || lines.isEmpty()) {
            throw inconsistent();
        }
        var first = lines.getFirst();
        var stock = new ArrayList<RoomAvailability>();
        for (int i = 0; i < lines.size(); i++) {
            var line = lines.get(i);
            if (!root.getCheckInDate().plusDays(i).equals(line.getStayDate())
                    || line.getQuantity() != first.getQuantity()
                    || !line.getRoomType().getId().equals(first.getRoomType().getId())
                    || !line.getRatePlan().getId().equals(first.getRatePlan().getId())) {
                throw inconsistent();
            }
            var row = inventory.findLockedByRoomType_IdAndStayDate(line.getRoomType().getId(), line.getStayDate())
                    .orElseThrow(this::inconsistent);
            em.refresh(row);
            stock.add(row);
        }
        return stock;
    }

    private void release(Booking root, List<BookingDetail> lines, List<RoomAvailability> stock) {
        for (int i = 0; i < lines.size(); i++) {
            stock.get(i).release(lines.get(i).getQuantity());
        }
        inventory.flush();
        bookings.flush();
    }

    private ResourceConflictException inconsistent() {
        return new ResourceConflictException("Dữ liệu tồn kho/đơn không nhất quán, chưa thể xử lý hết hạn");
    }
}
