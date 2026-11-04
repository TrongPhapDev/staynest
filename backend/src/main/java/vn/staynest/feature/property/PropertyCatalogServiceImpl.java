package vn.staynest.feature.property;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.staynest.dto.ResultPageDTO;
import vn.staynest.exception.InvalidRequestException;
import vn.staynest.exception.ResourceNotFoundException;
import vn.staynest.feature.partner.Partner;
import vn.staynest.feature.property.dto.PropertyPublicResponse;

@Service
public class PropertyCatalogServiceImpl implements PropertyCatalogService {
    private final PropertyRepository propertyRepository;

    public PropertyCatalogServiceImpl(PropertyRepository propertyRepository) {
        this.propertyRepository = propertyRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public ResultPageDTO<PropertyPublicResponse> list(int page, int size) {
        if (page < 0 || size < 1 || size > 50) {
            throw new InvalidRequestException("page phải >= 0; size từ 1 đến 50");
        }
        var pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id"));
        var result = propertyRepository.findAllByStatusAndPartner_Status(
                Property.PropertyStatus.ACTIVE, Partner.PartnerStatus.ACTIVE, pageable);
        var content = result.getContent().stream().map(PropertyPublicResponse::fromEntity).toList();
        return ResultPageDTO.of(content, result.getNumber(), result.getSize(), result.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public PropertyPublicResponse getById(Long id) {
        if (id == null || id <= 0) {
            throw new InvalidRequestException("id phải là số dương");
        }
        var property = propertyRepository.findByIdAndStatusAndPartner_Status(
                id, Property.PropertyStatus.ACTIVE, Partner.PartnerStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chỗ nghỉ"));
        return PropertyPublicResponse.fromEntity(property);
    }
}
