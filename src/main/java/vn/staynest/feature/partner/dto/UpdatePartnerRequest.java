package vn.staynest.feature.partner.dto;

import jakarta.validation.constraints.Size;
import vn.staynest.feature.partner.Partner;

public record UpdatePartnerRequest(
                @Size(max = 200, message = "Tên công ty tối đa 200 ký tự") String companyName,
                Partner.PartnerStatus status) {

}
