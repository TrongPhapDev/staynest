package vn.staynest.feature.promotion;

import jakarta.persistence.EntityManager;
import jakarta.validation.Validator;

import org.springframework.data.domain.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

import vn.staynest.dto.ResultPageDTO;
import vn.staynest.exception.*;
import vn.staynest.feature.booking.BookingRepository;
import vn.staynest.feature.promotion.dto.*;
import vn.staynest.feature.user.*;
import vn.staynest.security.SecurityUtil;

import java.math.BigDecimal;
import java.time.*;

@Service
public class PromotionService {
    private final PromotionRepository promotions;
    private final UserRepository users;
    private final BookingRepository bookings;
    private final SecurityUtil security;
    private final EntityManager em;
    private final Validator validator;
    private final Clock clock;

    public PromotionService(
            PromotionRepository promotions,
            UserRepository users,
            BookingRepository bookings,
            SecurityUtil security,
            EntityManager em,
            Validator validator,
            Clock clock) {
        this.promotions = promotions;
        this.users = users;
        this.bookings = bookings;
        this.security = security;
        this.em = em;
        this.validator = validator;
        this.clock = clock;
    }

    private void actor(boolean admin) {
        var user =
                users.findBookingActorByEmail(security.getCurrentUserEmail())
                        .orElseThrow(() -> new AccessDeniedException("Tài khoản không hợp lệ"));
        em.refresh(user);
        if (user.getStatus() != User.UserStatus.ACTIVE
                || admin && user.getRole() != User.UserRole.ADMIN)
            throw new AccessDeniedException("Tài khoản không có quyền");
    }

    private void validate(PromotionRequest r) {
        if (r == null
                || !validator.validate(r).isEmpty()
                || r.validTo().isBefore(r.validFrom())
                || r.type() == Promotion.Type.PERCENT
                        && r.value().compareTo(BigDecimal.valueOf(100)) > 0
                || r.type() == Promotion.Type.FIXED_AMOUNT
                        && (r.value().stripTrailingZeros().scale() > 0
                                || r.maxDiscountAmount() != null))
            throw new InvalidRequestException("Thông tin mã giảm giá không hợp lệ");
    }

    private Promotion locked(Long id) {
        if (id == null || id <= 0) throw new InvalidRequestException("ID phải dương");
        var p =
                promotions
                        .findLockedById(id)
                        .orElseThrow(
                                () -> new ResourceNotFoundException("Không tìm thấy mã giảm giá"));
        em.refresh(p);
        return p;
    }

    private LocalDate today() {
        return LocalDate.ofInstant(clock.instant(), ZoneId.of("Asia/Ho_Chi_Minh"));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PromotionResponse create(PromotionRequest r) {
        actor(true);
        validate(r);
        var p = Promotion.create(r.code());
        p.revise(
                r.type(),
                r.value(),
                r.maxDiscountAmount(),
                r.validFrom(),
                r.validTo(),
                r.usageLimit(),
                r.status(),r.minBookingAmount()==null?BigDecimal.ZERO:r.minBookingAmount());
        try {
            return PromotionResponse.from(promotions.saveAndFlush(p));
        } catch (org.springframework.dao.DataIntegrityViolationException ex) {
            throw new ResourceConflictException(
                    "Mã giảm giá bị trùng hoặc dữ liệu không hợp lệ", ex);
        }
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PromotionResponse update(Long id, PromotionRequest r) {
        actor(true);
        validate(r);
        var p = locked(id);
        if (!p.getCode().equals(r.code()))
            throw new InvalidRequestException("Không được đổi code của mã đã tạo");
        p.revise(
                r.type(),
                r.value(),
                r.maxDiscountAmount(),
                r.validFrom(),
                r.validTo(),
                r.usageLimit(),
                r.status(),r.minBookingAmount()==null?BigDecimal.ZERO:r.minBookingAmount());
        promotions.flush();
        return PromotionResponse.from(p);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void delete(Long id) {
        actor(true);
        var p = locked(id);
        if (p.getStatus() != Promotion.Status.INACTIVE
                || p.getUsedCount() != 0
                || bookings.existsByPromotion_Id(id))
            throw new ResourceConflictException("Mã đã dùng hoặc đang ACTIVE không thể xóa");
        promotions.delete(p);
        promotions.flush();
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public PromotionResponse detail(Long id) {
        actor(true);
        if (id == null || id <= 0) throw new InvalidRequestException("ID phải dương");
        return PromotionResponse.from(
                promotions
                        .findById(id)
                        .orElseThrow(
                                () -> new ResourceNotFoundException("Không tìm thấy mã giảm giá")));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public ResultPageDTO<PromotionResponse> list(int page, int size) {
        actor(true);
        if (page < 0 || size < 1 || size > 50 || (long) page * size > Integer.MAX_VALUE)
            throw new InvalidRequestException("Phân trang không hợp lệ");
        var result = promotions.findAll(PageRequest.of(page, size, Sort.by("id").descending()));
        return ResultPageDTO.of(
                result.getContent().stream().map(PromotionResponse::from).toList(),
                page,
                size,
                result.getTotalElements());
    }

    public record Quote(
            String code,
            BigDecimal originalPrice,
            BigDecimal discountAmount,
            BigDecimal totalPrice) {}

    @PreAuthorize("hasAnyRole('GUEST','PARTNER','ADMIN')")
    @Transactional(readOnly = true)
    public Quote quote(PromotionQuoteRequest r) {
        actor(false);
        if (r == null || !validator.validate(r).isEmpty())
            throw new InvalidRequestException("Thông tin báo giá không hợp lệ");
        var p =
                promotions
                        .findByCode(r.code())
                        .orElseThrow(
                                () -> new ResourceNotFoundException("Không tìm thấy mã giảm giá"));
        var discount = p.discount(r.originalPrice().setScale(0), today());
        return new Quote(
                p.getCode(), r.originalPrice(), discount, r.originalPrice().subtract(discount));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public Promotion lockForBooking(String code) {
        var p =
                promotions
                        .findLockedByCode(code)
                        .orElseThrow(
                                () -> new ResourceNotFoundException("Không tìm thấy mã giảm giá"));
        em.refresh(p);
        return p;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public Promotion lockForReturn(Long id) {
        var p =
                promotions
                        .findLockedById(id)
                        .orElseThrow(
                                () ->
                                        new ResourceConflictException(
                                                "Mã giảm giá của đơn không nhất quán"));
        em.refresh(p);
        return p;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public BigDecimal reserve(Promotion p, BigDecimal original) {
        var discount = p.discount(original, today());
        p.reserve();
        return discount;
    }
}
