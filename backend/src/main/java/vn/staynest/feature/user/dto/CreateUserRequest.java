package vn.staynest.feature.user.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.*;
import vn.staynest.feature.user.User;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

public record CreateUserRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(min = 2, max = 150) String fullName,
        @NotBlank String password,
        User.UserRole role) {
    public CreateUserRequest {
        email = email == null ? null : email.strip().toLowerCase(Locale.ROOT);
        fullName = fullName == null ? null : fullName.strip();
    }

    @AssertTrue(message = "Mật khẩu phải từ 8 đến 72 byte UTF-8")
    public boolean isPasswordWithinBCryptLimit() {
        if (password == null) return true;
        int bytes = password.getBytes(StandardCharsets.UTF_8).length;
        return bytes >= 8 && bytes <= 72;
    }

    @JsonAnySetter
    public void rejectUnknown(String field, Object value) {
        throw new IllegalArgumentException("Trường không được hỗ trợ: " + field);
    }
}
