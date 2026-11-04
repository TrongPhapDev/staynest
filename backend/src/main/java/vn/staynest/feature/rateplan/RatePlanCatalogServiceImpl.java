package vn.staynest.feature.rateplan;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.staynest.dto.ResultPageDTO;
import vn.staynest.exception.*;
import vn.staynest.feature.roomtype.*;
import vn.staynest.feature.property.Property;
import vn.staynest.feature.partner.Partner;
import vn.staynest.feature.cancellationpolicy.CancellationPolicy;
import vn.staynest.feature.rateplan.dto.RatePlanPublicResponse;

@Service
@Transactional(readOnly = true)
public class RatePlanCatalogServiceImpl implements RatePlanCatalogService {
        private final RatePlanRepository plans;
        private final RoomTypeRepository rooms;

        public RatePlanCatalogServiceImpl(RatePlanRepository plans, RoomTypeRepository rooms) {
                this.plans = plans;
                this.rooms = rooms;
        }

        @Override
        public ResultPageDTO<RatePlanPublicResponse> list(Long roomTypeId, int page, int size) {
                positive(roomTypeId);
                if (page < 0 || size < 1 || size > 50) {
                        throw new InvalidRequestException("page >= 0; size từ 1 đến 50");
                }
                rooms.findByIdAndStatusAndProperty_StatusAndProperty_Partner_Status(roomTypeId,
                                RoomType.RoomStatus.ACTIVE,
                                Property.PropertyStatus.ACTIVE, Partner.PartnerStatus.ACTIVE)
                                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy loại phòng"));
                var result = plans
                                .findAllByRoomType_IdAndStatusAndRoomType_StatusAndRoomType_Property_StatusAndRoomType_Property_Partner_StatusAndCancellationPolicy_Status(
                                                roomTypeId, RatePlan.RateStatus.ACTIVE, RoomType.RoomStatus.ACTIVE,
                                                Property.PropertyStatus.ACTIVE,
                                                Partner.PartnerStatus.ACTIVE, CancellationPolicy.PolicyStatus.ACTIVE,
                                                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id")));
                return ResultPageDTO.of(result.getContent().stream().map(RatePlanPublicResponse::fromEntity).toList(),
                                result.getNumber(), result.getSize(), result.getTotalElements());
        }

        @Override
        public RatePlanPublicResponse getById(Long id) {
                positive(id);
                return plans.findByIdAndStatusAndRoomType_StatusAndRoomType_Property_StatusAndRoomType_Property_Partner_StatusAndCancellationPolicy_Status(
                                id, RatePlan.RateStatus.ACTIVE, RoomType.RoomStatus.ACTIVE,
                                Property.PropertyStatus.ACTIVE,
                                Partner.PartnerStatus.ACTIVE, CancellationPolicy.PolicyStatus.ACTIVE)
                                .map(RatePlanPublicResponse::fromEntity)
                                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy gói giá"));
        }

        private void positive(Long id) {
                if (id == null || id <= 0) {
                        throw new InvalidRequestException("id phải là số dương");
                }
        }
}
