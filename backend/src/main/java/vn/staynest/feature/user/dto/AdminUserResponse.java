package vn.staynest.feature.user.dto;

import java.time.LocalDateTime;
import vn.staynest.feature.user.User;

public record AdminUserResponse(Long id, String email, String fullName, User.UserRole role,
        User.UserStatus status, LocalDateTime createdAt, LocalDateTime updatedAt) {
    public static AdminUserResponse fromEntity(User user) {
        return new AdminUserResponse(user.getId(), user.getEmail(), user.getFullName(), user.getRole(),
                user.getStatus(), user.getCreatedAt(), user.getUpdatedAt());
    }
}
