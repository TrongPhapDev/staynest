package vn.staynest.feature.booking;

import java.time.Clock;
import java.time.temporal.ChronoUnit;
import jakarta.persistence.EntityManager;
import org.springframework.dao.DataAccessException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.annotation.*;
import vn.staynest.exception.*;
import vn.staynest.feature.booking.dto.BookingStayResponse;
import vn.staynest.feature.partneraccount.*;
import vn.staynest.feature.property.*;
import vn.staynest.feature.user.User;

@Service
@PreAuthorize("hasAnyRole('PARTNER','ADMIN')")
@Transactional(propagation = Propagation.NOT_SUPPORTED)
public class BookingStayService {
    private final BookingStayTransactions transactions;

    public BookingStayService(BookingStayTransactions transactions) {
        this.transactions = transactions;
    }

    public BookingStayResponse checkIn(Long id) {
        if (id == null || id <= 0) {
            throw new InvalidRequestException("Booking ID phải dương");
        }
        try {
            return transactions.checkIn(id);
        } catch (DataAccessException | TransactionException | jakarta.persistence.PessimisticLockException
                | jakarta.persistence.LockTimeoutException | jakarta.persistence.OptimisticLockException ex) {
            throw new ResourceConflictException("Chưa thể check-in, vui lòng thử lại", ex);
        }
    }

    public BookingStayResponse complete(Long id) {
        if (id == null || id <= 0) {
            throw new InvalidRequestException("Booking ID phải dương");
        }
        try {
            return transactions.complete(id);
        } catch (DataAccessException | TransactionException | jakarta.persistence.PessimisticLockException
                | jakarta.persistence.LockTimeoutException | jakarta.persistence.OptimisticLockException ex) {
            throw new ResourceConflictException("Chưa thể hoàn tất lưu trú, vui lòng thử lại", ex);
        }
    }

    public BookingStayResponse noShow(Long id) {
        if (id == null || id <= 0) {
            throw new InvalidRequestException("Booking ID phải dương");
        }
        try {
            return transactions.noShow(id);
        } catch (DataAccessException | TransactionException | jakarta.persistence.PessimisticLockException
                | jakarta.persistence.LockTimeoutException | jakarta.persistence.OptimisticLockException ex) {
            throw new ResourceConflictException("Chưa thể xác nhận no-show, vui lòng thử lại", ex);
        }
    }
}

@Service
class BookingStayTransactions {
    private final BookingReadAccess access;
    private final BookingRepository bookings;
    private final PartnerRepository partners;
    private final PropertyRepository properties;
    private final EntityManager em;
    private final Clock clock;

    public BookingStayTransactions(BookingReadAccess access, BookingRepository bookings, PartnerRepository partners,
            PropertyRepository properties, EntityManager em, Clock clock) {
        this.access = access;
        this.bookings = bookings;
        this.partners = partners;
        this.properties = properties;
        this.em = em;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED, timeout = 15)
    public BookingStayResponse checkIn(Long id) {
        var root = lockOperationalBooking(id);
        if (root.checkIn(clock.instant().truncatedTo(ChronoUnit.MICROS))) {
            bookings.flush();
        }
        return BookingStayResponse.from(root);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED, timeout = 15)
    public BookingStayResponse complete(Long id) {
        var root = lockOperationalBooking(id);
        if (root.complete(clock.instant().truncatedTo(ChronoUnit.MICROS))) {
            bookings.flush();
        }
        return BookingStayResponse.from(root);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED, timeout = 15)
    public BookingStayResponse noShow(Long id) {
        var root = lockOperationalBooking(id);
        if (root.noShow(clock.instant().truncatedTo(ChronoUnit.MICROS))) {
            bookings.flush();
        }
        return BookingStayResponse.from(root);
    }

    private Booking lockOperationalBooking(Long id) {
        var actor = access.actor(true);
        if (actor.getRole() != User.UserRole.PARTNER && actor.getRole() != User.UserRole.ADMIN) {
            throw new AccessDeniedException("Chỉ Partner hoặc Admin được vận hành lưu trú");
        }
        var candidate = bookings.findById(id).orElseThrow(access::notFound);
        Long propertyId = candidate.getProperty().getId();
        if (actor.getRole() == User.UserRole.PARTNER) {
            var property = properties.findById(propertyId).orElseThrow(access::notFound);
            Long partnerId = property.getPartner().getId();
            var partner = partners.findSnapshotById(partnerId).orElseThrow(access::notFound);
            em.refresh(partner);
            if (!actor.getId().equals(partner.getUserId()) || partner.getStatus() != Partner.PartnerStatus.ACTIVE) {
                throw access.notFound();
            }
            var lockedProperty = properties.findSnapshotById(propertyId).orElseThrow(access::notFound);
            em.refresh(lockedProperty);
            if (!partnerId.equals(lockedProperty.getPartner().getId())) {
                throw access.notFound();
            }
        }
        var root = bookings.findLockedById(id).orElseThrow(access::notFound);
        em.refresh(root);
        if (!propertyId.equals(root.getProperty().getId())) {
            throw new ResourceConflictException("Quan hệ cơ sở của đơn đã thay đổi");
        }
        return root;
    }
}
