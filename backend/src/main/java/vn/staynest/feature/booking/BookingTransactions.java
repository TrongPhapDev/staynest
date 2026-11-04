package vn.staynest.feature.booking;

import java.time.*;
import java.util.*;
import jakarta.persistence.EntityManager;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import vn.staynest.exception.*;
import vn.staynest.security.SecurityUtil;
import vn.staynest.feature.booking.dto.BookingResponse;
import vn.staynest.feature.availability.*;
import vn.staynest.feature.user.*;
import vn.staynest.feature.partner.*;
import vn.staynest.feature.property.*;
import vn.staynest.feature.roomtype.*;
import vn.staynest.feature.rateplan.*;
import vn.staynest.feature.cancellationpolicy.*;

@Service
public class BookingTransactions {
    private final UserRepository users;
    private final PartnerRepository partners;
    private final PropertyRepository properties;
    private final RoomTypeRepository rooms;
    private final RatePlanRepository rates;
    private final CancellationPolicyRepository policies;
    private final RoomAvailabilityRepository inventory;
    private final BookingRepository bookings;
    private final BookingDetailRepository details;
    private final BookingPolicySnapshotRepository snapshots;
    private final BookingDraftFactory factory;
    private final SecurityUtil security;
    private final EntityManager em;
    private final Clock clock;
    private final BookingExpiration expiration;

    public BookingTransactions(UserRepository users, PartnerRepository partners, PropertyRepository properties,
            RoomTypeRepository rooms,
            RatePlanRepository rates, CancellationPolicyRepository policies, RoomAvailabilityRepository inventory,
            BookingRepository bookings,
            BookingDetailRepository details, BookingPolicySnapshotRepository snapshots, BookingDraftFactory factory,
            SecurityUtil security, EntityManager em, Clock clock, BookingExpiration expiration) {
        this.users = users;
        this.partners = partners;
        this.properties = properties;
        this.rooms = rooms;
        this.rates = rates;
        this.policies = policies;
        this.inventory = inventory;
        this.bookings = bookings;
        this.details = details;
        this.snapshots = snapshots;
        this.factory = factory;
        this.security = security;
        this.em = em;
        this.clock = clock;
        this.expiration = expiration;
    }

    static class ExistingBooking extends RuntimeException {
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED, timeout = 15)
    public BookingResponse replay(BookingCommand command) {
        User actor = actor();
        Booking candidate = bookings.findByUser_IdAndIdempotencyKey(actor.getId(), command.idempotencyKey())
                .orElse(null);
        if (candidate == null) {
            return null;
        }
        Booking root = bookings.findLockedById(candidate.getId()).orElseThrow(this::changed);
        em.refresh(root);
        if (!root.getRequestHash().equals(command.requestHash())) {
            throw new ResourceConflictException("Key đã được dùng cho nội dung đặt phòng khác");
        }
        var lines = details.findAllByBooking_IdOrderByStayDateAsc(root.getId());
        if (lines.size() != java.time.temporal.ChronoUnit.DAYS.between(root.getCheckInDate(), root.getCheckOutDate())) {
            throw changed();
        }
        for (int i = 0; i < lines.size(); i++) {
            var line = lines.get(i);
            var request = command.request();
            if (!root.getCheckInDate().plusDays(i).equals(line.getStayDate())
                    || line.getQuantity() != request.quantity()
                    || !line.getRoomType().getId().equals(request.roomTypeId())
                    || !line.getRatePlan().getId().equals(request.ratePlanId())) {
                throw changed();
            }
        }
        expiration.expireLocked(root, lines);
        return response(root, lines);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED, timeout = 15)
    public BookingCreateResult create(BookingCommand command) {
        User actor = actor();
        existing(actor, command);
        var request = command.request();
        BookingRequestValidator.validateStay(request.checkInDate(), request.checkOutDate(), clock.instant());
        RatePlan candidate = rates.findById(request.ratePlanId()).orElseThrow(this::notFound);
        Long policyId = candidate.getCancellationPolicy().getId();
        var policy = policies.findSnapshotById(policyId).orElseThrow(this::notFound);
        em.refresh(policy);

        Property candidateProperty = properties.findById(request.propertyId()).orElseThrow(this::notFound);
        Long partnerId = candidateProperty.getPartner().getId();
        Partner partner = partners.findSnapshotById(partnerId).orElseThrow(this::notFound);
        em.refresh(partner);
        Property property = properties.findSnapshotById(request.propertyId()).orElseThrow(this::notFound);
        em.refresh(property);
        RoomType room = rooms.findSnapshotById(request.roomTypeId()).orElseThrow(this::notFound);
        em.refresh(room);
        RatePlan rate = rates.findSnapshotById(request.ratePlanId()).orElseThrow(this::notFound);
        em.refresh(rate);
        if (!partnerId.equals(property.getPartner().getId())
                || !policyId.equals(rate.getCancellationPolicy().getId())) {
            throw changed();
        }
        if (!property.getId().equals(room.getProperty().getId()) || !room.getId().equals(rate.getRoomType().getId())) {
            throw new InvalidRequestException("Room/Rate không thuộc chỗ nghỉ đã chọn");
        }
        existing(actor, command);
        var stock = new ArrayList<RoomAvailability>();
        for (LocalDate day = request.checkInDate(); day.isBefore(request.checkOutDate()); day = day.plusDays(1)) {
            var row = inventory.findLockedByRoomType_IdAndStayDate(room.getId(), day)
                    .orElseThrow(() -> new InsufficientRoomsException("Không đủ phòng cho toàn bộ kỳ lưu trú"));
            em.refresh(row);
            stock.add(row);
        }

        existing(actor, command);
        var prices = new ArrayList<BookingNightPrice>();
        for (var row : stock) {
            if (row.getRoomsAvailable() < request.quantity()) {
                throw new InsufficientRoomsException("Không đủ phòng cho toàn bộ kỳ lưu trú");
            }
            var base = row.getPriceOverride() == null ? room.getBasePrice() : row.getPriceOverride();
            prices.add(new BookingNightPrice(row.getStayDate(),
                    RatePriceCalculator.calculateNightly(base, rate.getPriceModifierPercent())));
        }
        var draft = factory.create(actor, property, room, rate, command, prices, clock.instant());

        for (var row : stock) {
            row.reserve(request.quantity());
        }
        bookings.saveAndFlush(draft.booking());
        details.saveAllAndFlush(draft.details());
        snapshots.saveAndFlush(draft.policySnapshot());
        inventory.flush();
        return new BookingCreateResult(BookingResponse.from(draft.booking(), draft.details(), draft.policySnapshot()),
                true);
    }

    private User actor() {
        User user = users.findBookingActorByEmail(security.getCurrentUserEmail())
                .orElseThrow(() -> new AccessDeniedException("Tài khoản không hợp lệ"));
        em.refresh(user);
        if (user.getStatus() != User.UserStatus.ACTIVE || user.getRole() == null) {
            throw new AccessDeniedException("Tài khoản không được phép đặt phòng");
        }
        return user;
    }

    private void existing(User actor, BookingCommand command) {
        if (bookings.findByUser_IdAndIdempotencyKey(actor.getId(), command.idempotencyKey()).isPresent()) {
            throw new ExistingBooking();
        }
    }

    private BookingResponse response(Booking root, List<BookingDetail> lines) {
        return BookingResponse.from(root, lines, snapshots.findByBooking_Id(root.getId()).orElseThrow(this::changed));
    }

    private ResourceNotFoundException notFound() {
        return new ResourceNotFoundException("Không tìm thấy dữ liệu đặt phòng");
    }

    private ResourceConflictException changed() {
        return new ResourceConflictException("Dữ liệu đặt phòng đã thay đổi hoặc không nhất quán");
    }
}
