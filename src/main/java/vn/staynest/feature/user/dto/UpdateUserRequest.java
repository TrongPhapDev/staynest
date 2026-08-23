package vn.staynest.feature.user.dto;

import jakarta.validation.constraints.Size;
import vn.staynest.feature.user.User;

public record UpdateUserRequest(
        @Size(min = 2, max = 150, message = "Họ tên phải từ 2-150 ký tự") String fullName, // nullable — partial update

        User.UserRole role // nullable — partial update
) {

}
