package vn.staynest.feature.partner;

import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

import vn.staynest.dto.ResultPageDTO;
import vn.staynest.exception.DuplicateResourceException;
import vn.staynest.exception.InvalidRequestException;
import vn.staynest.exception.ResourceConflictException;
import vn.staynest.exception.ResourceNotFoundException;
import vn.staynest.feature.partner.dto.CreatePartnerRequest;
import vn.staynest.feature.partner.dto.PartnerResponse;
import vn.staynest.feature.partner.dto.UpdatePartnerRequest;
import vn.staynest.feature.user.User;
import vn.staynest.feature.user.UserRepository;
import vn.staynest.security.SecurityUtil;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PartnerServiceImpl implements PartnerService {
    private final PartnerRepository partnerRepository;
    private final UserRepository userRepository;
    private final SecurityUtil securityUtil;

    public PartnerServiceImpl(
            PartnerRepository partnerRepository,
            UserRepository userRepository,
            SecurityUtil securityUtil) {
        this.partnerRepository = partnerRepository;
        this.userRepository = userRepository;
        this.securityUtil = securityUtil;
    }

    @Override
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public PartnerResponse getById(Long id) {
        requireActiveAdmin();

        Partner partner = partnerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy Partner: " + id));

        return PartnerResponse.fromEntity(partner);
    }

    @Override
    @PreAuthorize("hasRole('ADMIN')") // chan role JWT khong phai admin
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PartnerResponse create(CreatePartnerRequest request) {
        User actor = userRepository.findByEmail(securityUtil.getCurrentUserEmail())
                .orElseThrow(() -> new AccessDeniedException(
                        "Tài khoản quản trị không còn hợp lệ"));

        if (actor.getRole() != User.UserRole.ADMIN
                || actor.getStatus() != User.UserStatus.ACTIVE) {
            throw new AccessDeniedException("Bạn không có quyền tạo Partner");
        }

        User target = userRepository.findByIdForUpdate(request.userId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy user: " + request.userId()));

        if (partnerRepository.existsByUserId(target.getId())) {
            throw new DuplicateResourceException("User đã có hồ sơ Partner");
        }

        if (target.getRole() == User.UserRole.ADMIN
                || target.getStatus() != User.UserStatus.ACTIVE) {
            throw new AccessDeniedException(
                    "Không thể tạo Partner cho tài hoản AMIN hoặc bị khóa");
        }

        var partner = new Partner();
        partner.setUserId(target.getId());
        partner.setCompanyName(request.companyName().trim());
        partner.setStatus(Partner.PartnerStatus.PENDING); // do backend quyet dinh

        Partner savePartner = partnerRepository.saveAndFlush(partner);

        target.setRole(User.UserRole.PARTNER);
        userRepository.save(target); // cung transaction voi tao partner

        return PartnerResponse.fromEntity(savePartner); // chi mapping
    }

    @Override
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PartnerResponse update(Long id, UpdatePartnerRequest request) {
        requireActiveAdmin();

        if (request.companyName() == null && request.status() == null) {
            throw new InvalidRequestException("Cần gửi companyName hoặc status");
        }

        String companyName = request.companyName() == null
                ? null
                : request.companyName().trim();

        if (companyName != null && companyName.isBlank()) {
            throw new InvalidRequestException("Tên công ty không được để trống");
        }

        Partner partner = partnerRepository.findLockedById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy Partner: " + id));

        if (companyName != null) {
            partner.setCompanyName(companyName);
        }

        if (request.status() != null) {
            partner.setStatus(request.status());
        }

        partnerRepository.flush();
        return PartnerResponse.fromEntity(partner);
    }

    private void requireActiveAdmin() {
        User actor = userRepository.findByEmail(securityUtil.getCurrentUserEmail())
                .orElseThrow(() -> new AccessDeniedException(
                        "Tài khoản quản trị không còn hợp lệ"));
        if (actor.getRole() != User.UserRole.ADMIN
                || actor.getStatus() != User.UserStatus.ACTIVE) {
            throw new AccessDeniedException("Bạn không có quyền quản lý Partner");
        }
    }

    @Override 
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public ResultPageDTO<PartnerResponse> list(
        int page, int size, String sort, Partner.PartnerStatus status
    ){
        requireActiveAdmin();
        
        if(page < 0 || size < 1 || size > 50){
            throw new InvalidRequestException("page phải >= 0; size từ 1 đến 50");
        }

        if (sort == null) {
            throw new InvalidRequestException("sort phải có dạng field, asc hoặc field,desc");

        }

        String[] parts = sort.split(",", -1);
        if (parts.length != 2){
            throw new InvalidRequestException("sort phải có dạng field,asc hoặc field,desc");
        }
        String field = parts[0].trim();
        String direction = parts[1].trim();
        if (!Set.of("id", "companyName", "createdAt").contains(field)
            || !(direction.equalsIgnoreCase("asc") ||
        direction.equalsIgnoreCase("desc"))){
            throw new InvalidRequestException("Sort chỉ hỗ trợ id/companyName/createdAt và asc/desc");
        }

        Sort ordering = Sort.by(Sort.Direction.fromString(direction), field);
        if (!field.equals("id")){
            ordering = ordering.and(Sort.by("id"));
        }

        PageRequest pageable = PageRequest.of(page, size, ordering); 
    Page<Partner> result = status == null
            ? partnerRepository.findAll(pageable)
            : partnerRepository.findAllByStatus(status, pageable); 

    var content = result.getContent().stream()
            .map(PartnerResponse::fromEntity)
            .toList(); 

    return ResultPageDTO.of(content, result.getNumber(),
            result.getSize(), result.getTotalElements());
    }

    @Override
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void delete(Long id) {
        requireActiveAdmin();

        Partner partner = partnerRepository.findLockedById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy Partner: " + id));

        if (partner.getStatus() != Partner.PartnerStatus.PENDING) {
            throw new ResourceConflictException("Chỉ được xóa hồ sơ Partner PENDING");
        }

        try {
            partnerRepository.delete(partner);
            partnerRepository.flush();
        } catch (DataIntegrityViolationException ex) {
            throw new ResourceConflictException(
                    "Partner đang được dữ liệu khác tham chiếu, không thể xóa", ex);
        }
    }
}
