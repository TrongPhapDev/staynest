package vn.staynest.feature.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "Họ tên không được để trống") String fullName,

        @NotBlank @Email(message = "Email không đúng định dạng") String email,

        @NotBlank @Size(min = 8, message = "Mật khẩu tối thiểu 8 ký tự") String password) {

}
