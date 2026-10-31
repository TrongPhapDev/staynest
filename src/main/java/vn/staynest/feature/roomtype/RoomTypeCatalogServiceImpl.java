package vn.staynest.feature.roomtype;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.staynest.dto.ResultPageDTO;
import vn.staynest.exception.InvalidRequestException;
import vn.staynest.exception.ResourceNotFoundException;
import vn.staynest.feature.partner.Partner;
import vn.staynest.feature.property.Property;
import vn.staynest.feature.property.PropertyRepository;
import vn.staynest.feature.roomtype.dto.RoomTypePublicResponse;

@Service
@Transactional(readOnly = true)
public class RoomTypeCatalogServiceImpl implements RoomTypeCatalogService {
    private final RoomTypeRepository rooms;
    private final PropertyRepository properties;

    public RoomTypeCatalogServiceImpl(RoomTypeRepository rooms, PropertyRepository properties) {
        this.rooms = rooms;
        this.properties = properties;
    }

    @Override
    public ResultPageDTO<RoomTypePublicResponse> list(Long propertyId, int page, int size) {
        requirePositive(propertyId);
        if (page < 0 || size < 1 || size > 50) {
            throw new InvalidRequestException("page >= 0; size từ 1 đến 50");
        }
        properties
                .findByIdAndStatusAndPartner_Status(propertyId, Property.PropertyStatus.ACTIVE,
                        Partner.PartnerStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chỗ nghỉ"));
        var result = rooms.findAllByProperty_IdAndStatusAndProperty_StatusAndProperty_Partner_Status(
                propertyId, RoomType.RoomStatus.ACTIVE, Property.PropertyStatus.ACTIVE, Partner.PartnerStatus.ACTIVE,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id")));
        var content = result.getContent().stream().map(RoomTypePublicResponse::fromEntity).toList();
        return ResultPageDTO.of(content, result.getNumber(), result.getSize(), result.getTotalElements());
    }

    @Override
    public RoomTypePublicResponse getById(Long id) {
        requirePositive(id);
        return rooms.findByIdAndStatusAndProperty_StatusAndProperty_Partner_Status(id, RoomType.RoomStatus.ACTIVE,
                Property.PropertyStatus.ACTIVE, Partner.PartnerStatus.ACTIVE)
                .map(RoomTypePublicResponse::fromEntity)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy loại phòng"));
    }

    private void requirePositive(Long id) {
        if (id == null || id <= 0) {
            throw new InvalidRequestException("id phải là số dương");
        }
    }
}
