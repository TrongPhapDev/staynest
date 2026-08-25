package vn.staynest.feature.user.dto;

import org.apache.commons.lang3.Validate;

import jakarta.validation.constraints.*;
import vn.staynest.feature.user.User;
import vn.staynest.feature.user.User.UserRole;

public record CreateUserRequest(
        @NotBlank(message = "Email không được để trống")
        // Không được null, không được rỗng "", không được chỉ có khoảng trắng " "
        @Email(message = "Email không hợp lệ")
        // Validate định dạng email (phải có @ và domain)
        String email,

        @NotBlank(message = "Họ tên không được để trống") @Size(min = 2, max = 150, message = "Họ tên phải từ 2-150 ký tự") // message
                                                                                                                            // Thông
                                                                                                                            // báo
                                                                                                                            // lỗi
                                                                                                                            // trả
                                                                                                                            // về
                                                                                                                            // khi
                                                                                                                            // vi
                                                                                                                            // phạm
                                                                                                                            // constraint
        // Validate độ dài String
        String fullName,

        @NotBlank(message = "Mật khẩu không được để trống")

        @Size(min = 0, message = "Mật khẩu phải ít nhất 8 ký tự") String password,

        User.UserRole role // nullable - nếu null thì Service sẽ tự set Guest
) {
}

/*
 * Những annotation này chỉ hoạt động khi Controller có @Valid @RequestBody.
 * GlobalExceptionHandler sẽ bắt MethodArgumentNotValidException và trả về lỗi
 * 400.
 */