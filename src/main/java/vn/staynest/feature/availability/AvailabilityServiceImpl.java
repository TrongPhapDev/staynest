package vn.staynest.feature.availability;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import jakarta.persistence.*;
import jakarta.validation.Validator;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.staynest.exception.*;
import vn.staynest.feature.availability.dto.*;
import vn.staynest.feature.partner.*;
import vn.staynest.feature.property.*;
import vn.staynest.feature.roomtype.*;
import vn.staynest.feature.user.*;
import vn.staynest.security.SecurityUtil;

@Service
@PreAuthorize("hasAnyRole('PARTNER', 'ADMIN')")
public class AvailabilityServiceImpl implements AvailabilityService {
    private static final ZoneId STAY_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private final RoomAvailabilityRepository inventory;
    private final RoomTypeRepository rooms;
    private final PropertyRepository properties;
    private final PartnerRepository partners;
    private final UserRepository users;
    private final SecurityUtil security;
    private final EntityManager em;
    private final Validator validator;
    private final Clock clock;

    public AvailabilityServiceImpl(RoomAvailabilityRepository inventory, RoomTypeRepository rooms,
            PropertyRepository properties,
            PartnerRepository partners, UserRepository users, SecurityUtil security, EntityManager em,
            Validator validator, Clock clock) {
        this.inventory = inventory;
        this.rooms = rooms;
        this.properties = properties;
        this.partners = partners;
        this.users = users;
        this.security = security;
        this.em = em;
        this.validator = validator;
        this.clock = clock;
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AvailabilityResponse upsert(UpsertAvailabilityRequest request) {
        User actor = actor();
        if (request == null || !validator.validate(request).isEmpty()) {
            throw new InvalidRequestException("Tồn kho không hợp lệ");
        }
        if (request.stayDate().isBefore(today())) {
            throw new InvalidRequestException("Không sửa tồn kho ngày quá khứ");
        }
        try {
            RoomType room = lockRoom(actor, request.roomTypeId());
            RoomAvailability row = loadRow(room, request);
            row.reviseCapacity(request.totalRooms(),
                    request.priceOverride() == null ? null : request.priceOverride().setScale(0));
            if (row.getId() == null) {
                row = inventory.saveAndFlush(row);
            } else {
                inventory.flush();
            }
            return AvailabilityResponse.fromEntity(row);
        } catch (PessimisticLockingFailureException | PessimisticLockException | LockTimeoutException ex) {
            throw new ResourceConflictException("Tồn kho đang được xử lý, vui lòng tải lại và thử tiếp", ex);
        } catch (OptimisticLockingFailureException | OptimisticLockException ex) {
            throw new ResourceConflictException("Tồn kho đã thay đổi, vui lòng tải lại phiên bản mới", ex);
        } catch (DataIntegrityViolationException ex) {
            throw new ResourceConflictException("Ngày tồn kho đã tồn tại hoặc dữ liệu xung đột, vui lòng tải lại", ex);
        }
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public List<AvailabilityResponse> bulk(BulkAvailabilityRequest request) {
        User actor = actor();
        if (request == null || !validator.validate(request).isEmpty()) {
            throw new InvalidRequestException("Batch tồn kho không hợp lệ");
        }
        var dates = new java.util.HashSet<LocalDate>();
        for (var item : request.items()) {
            if (!dates.add(item.stayDate())) {
                throw new InvalidRequestException("Không được trùng ngày trong batch");
            }
            requireCurrentDate(item.stayDate());
        }
        var sorted = request.items().stream()
                .sorted(java.util.Comparator.comparing(BulkAvailabilityRequest.Item::stayDate)).toList();
        try {
            RoomType room = lockRoom(actor, request.roomTypeId());
            var prepared = new java.util.ArrayList<Prepared>();
                                                                                  
                                    
            for (var item : sorted) {
                var command = new UpsertAvailabilityRequest(request.roomTypeId(), item.stayDate(), item.totalRooms(),
                        item.priceOverride(), item.expectedVersion());
                RoomAvailability row = loadRow(room, command);
                row.validateCapacity(command.totalRooms());
                prepared.add(new Prepared(command, row));
            }
            requireCurrentDate(sorted.getFirst().stayDate());
            var result = new java.util.ArrayList<RoomAvailability>();
            for (var change : prepared) {
                var command = change.command();
                var row = change.row();
                row.reviseCapacity(command.totalRooms(),
                        command.priceOverride() == null ? null : command.priceOverride().setScale(0));
                result.add(row.getId() == null ? inventory.save(row) : row);
            }
            inventory.flush();
            return result.stream().map(AvailabilityResponse::fromEntity).toList();
        } catch (PessimisticLockingFailureException | PessimisticLockException | LockTimeoutException ex) {
            throw new ResourceConflictException("Tồn kho đang được xử lý, vui lòng tải lại và thử tiếp", ex);
        } catch (OptimisticLockingFailureException | OptimisticLockException ex) {
            throw new ResourceConflictException("Tồn kho đã thay đổi, vui lòng tải lại phiên bản mới", ex);
        } catch (DataIntegrityViolationException ex) {
            throw new ResourceConflictException("Ngày tồn kho đã tồn tại hoặc dữ liệu xung đột, vui lòng tải lại", ex);
        }
    }

    private record Prepared(UpsertAvailabilityRequest command, RoomAvailability row) {
    }

    private RoomType lockRoom(User actor, Long roomTypeId) {
        RoomType candidate = rooms.findById(roomTypeId).orElseThrow(this::notFound);
        Long propertyId = candidate.getProperty().getId();
        Long partnerId = candidate.getProperty().getPartner().getId();
        owner(actor, candidate.getProperty().getPartner());
        Partner partner = partners.findLockedById(partnerId).orElseThrow(this::notFound);
        em.refresh(partner);
        owner(actor, partner);
        activePartner(actor, partner);
        Property property = properties.findLockedById(propertyId).orElseThrow(this::notFound);
        em.refresh(property);
        if (!partnerId.equals(property.getPartner().getId())) {
            throw relationChanged();
        }
        RoomType room = rooms.findLockedById(roomTypeId).orElseThrow(this::notFound);
        em.refresh(room);
        if (!propertyId.equals(room.getProperty().getId())) {
            throw relationChanged();
        }
        return room;
    }

    private RoomAvailability loadRow(RoomType room, UpsertAvailabilityRequest request) {
        requireCurrentDate(request.stayDate());
        RoomAvailability row = inventory.findLockedByRoomType_IdAndStayDate(room.getId(), request.stayDate())
                .orElse(null);
        if (row == null) {
            if (request.expectedVersion() != null) {
                throw stale();
            }
            row = new RoomAvailability();
            row.setRoomType(room);
            row.setStayDate(request.stayDate());
        } else {
            em.refresh(row);
            if (!java.util.Objects.equals(room.getId(), row.getRoomType().getId())
                    || !request.stayDate().equals(row.getStayDate())) {
                throw relationChanged();
            }
            if (request.expectedVersion() == null || !request.expectedVersion().equals(row.getVersion())) {
                throw stale();
            }
        }
        requireCurrentDate(request.stayDate());
        return row;
    }

    private void requireCurrentDate(LocalDate day) {
        if (day.isBefore(today())) {
            throw new InvalidRequestException("Ngày lưu trú đã qua, hãy tải lại");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<AvailabilityResponse> listMine(Long roomTypeId, LocalDate from, LocalDate to) {
        User actor = actor();
        if (roomTypeId == null || roomTypeId <= 0 || from == null || to == null || !to.isAfter(from)
                || from.isBefore(today()) || ChronoUnit.DAYS.between(from, to) > 90) {
            throw new InvalidRequestException("roomTypeId phải dương; khoảng [from,to) từ hôm nay, dài 1–90 ngày");
        }
        RoomType room = rooms.findById(roomTypeId).orElseThrow(this::notFound);
        Partner partner = room.getProperty().getPartner();
        owner(actor, partner);
        if (actor.getRole() != User.UserRole.ADMIN) {
            activePartner(actor, partner);
        }
        return inventory
                .findAllByRoomType_IdAndStayDateGreaterThanEqualAndStayDateLessThanOrderByStayDateAsc(roomTypeId, from,
                        to)
                .stream().map(AvailabilityResponse::fromEntity).toList();
    }

    private User actor() {
        User actor = users.findByEmail(security.getCurrentUserEmail())
                .orElseThrow(() -> new AccessDeniedException("Tài khoản không còn hợp lệ"));
        if (actor.getStatus() != User.UserStatus.ACTIVE
                || (actor.getRole() != User.UserRole.PARTNER && actor.getRole() != User.UserRole.ADMIN)) {
            throw new AccessDeniedException("Bạn không có quyền quản lý tồn kho");
        }
        return actor;
    }

    private void owner(User actor, Partner partner) {
        if (actor.getRole() != User.UserRole.ADMIN && !actor.getId().equals(partner.getUserId())) {
            throw notFound();
        }
    }

    private void activePartner(User actor, Partner partner) {
        if (partner.getStatus() != Partner.PartnerStatus.ACTIVE) {
            if (actor.getRole() == User.UserRole.ADMIN) {
                throw new ResourceConflictException("Partner phải ACTIVE để sửa tồn kho");
            }
            throw new AccessDeniedException("Hồ sơ Partner phải ACTIVE");
        }
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(STAY_ZONE));
    }

    private ResourceNotFoundException notFound() {
        return new ResourceNotFoundException("Không tìm thấy loại phòng");
    }

    private ResourceConflictException relationChanged() {
        return new ResourceConflictException("Quan hệ danh mục đã đổi, hãy tải lại");
    }

    private ResourceConflictException stale() {
        return new ResourceConflictException("Phiên bản tồn kho đã thay đổi, hãy tải lại trước khi sửa");
    }
}
