package vn.staynest.feature.booking;

import vn.staynest.feature.booking.read.BookingListQuery;

import jakarta.persistence.EntityManager;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import vn.staynest.security.SecurityUtil;
import vn.staynest.feature.user.*;
import vn.staynest.feature.property.*;
import vn.staynest.feature.partneraccount.*;
import vn.staynest.exception.ResourceNotFoundException;

@Component
public class BookingReadAccess {
    private final UserRepository users;
    private final PartnerRepository partners;
    private final PropertyRepository properties;
    private final SecurityUtil security;
    private final EntityManager em;

    public BookingReadAccess(UserRepository users, PartnerRepository partners, PropertyRepository properties,
            SecurityUtil security, EntityManager em) {
        this.users = users;
        this.partners = partners;
        this.properties = properties;
        this.security = security;
        this.em = em;
    }

    public User actor(boolean lock) {
        var user = (lock ? users.findBookingActorByEmail(security.getCurrentUserEmail())
                : users.findByEmail(security.getCurrentUserEmail()))
                .orElseThrow(() -> new AccessDeniedException("Tài khoản không hợp lệ"));
        em.refresh(user);
        if (user.getStatus() != User.UserStatus.ACTIVE || user.getRole() == null) {
            throw new AccessDeniedException("Tài khoản không hợp lệ");
        }
        return user;
    }

    public void listScope(User actor, BookingListQuery query) {
        if (query.view() == BookingListQuery.View.ADMIN && actor.getRole() != User.UserRole.ADMIN) {
            throw new AccessDeniedException("Chỉ Admin được xem toàn bộ đơn");
        }
        if (query.view() != BookingListQuery.View.PROPERTY) {
            return;
        }
        if (actor.getRole() != User.UserRole.ADMIN && actor.getRole() != User.UserRole.PARTNER) {
            throw new AccessDeniedException("Không có quyền quản lý đơn cơ sở");
        }
        var property = properties.findById(query.propertyId()).orElseThrow(this::notFound);
        em.refresh(property);
        if (actor.getRole() == User.UserRole.ADMIN) {
            return;
        }
        var partner = property.getPartner();
        em.refresh(partner);
        if (!actor.getId().equals(partner.getUserId())) {
            throw notFound();
        }
        if (partner.getStatus() != Partner.PartnerStatus.ACTIVE) {
            throw new AccessDeniedException("Partner phải ACTIVE để quản lý đơn cơ sở");
        }
    }

    public void lockOperationalOwner(User actor, Booking root) {
        if (actor.getRole() == User.UserRole.ADMIN || actor.getId().equals(root.getUser().getId())) {
            return;
        }
        if (actor.getRole() != User.UserRole.PARTNER) {
            throw notFound();
        }
        var partner = partners.findSnapshotById(root.getProperty().getPartner().getId()).orElseThrow(this::notFound);
        em.refresh(partner);
        if (!actor.getId().equals(partner.getUserId()) || partner.getStatus() != Partner.PartnerStatus.ACTIVE) {
            throw notFound();
        }
    }

    public ResourceNotFoundException notFound() {
        return new ResourceNotFoundException("Không tìm thấy đơn hoặc cơ sở trong phạm vi truy cập");
    }
}
