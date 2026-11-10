package vn.staynest.feature.partneraccount.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CreatePartnerRequest(
                @NotNull(message = "User ID không được để trống") @Positive(message = "User ID phải lớn hơn 0") Long userId,

                @NotBlank(message = "Tên đối tác không được để trống") @Size(max = 200, message = "Tên đối tác tối đa 200 ký tự") String companyName) {

}
