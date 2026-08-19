package vn.staynest.feature.user.dto;

import java.time.LocalDateTime;

import vn.staynest.feature.user.User;

public record UserResponse(
        Long id,
        String email,
        String fullName,
        User.UserRole role,
        LocalDateTime createdAt) {
    public static UserResponse fromEntity(User user) {
        return new UserResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getRole(),
                user.getCreatedAt());
    }
}

/*
 * Tại sao không trả thẳng User entity? Vì entity có passwordHash —
 * \nếu lỡ expose ra API thì rất nguy hiểm. DTO chỉ chứa dữ liệu an toàn cần
 * thiết.
 */

/*
 * fromEntity() là static factory method — pattern chuẩn của project: convert
 * Entity
 * → DTO ngay trong DTO class, Service chỉ cần gọi UserResponse.fromEntity(user)
 */

/*
 * Record tự sinh constructor, getter (gọi bằng tên field: response.email()),
 * equals(), hashCode(), toString() — không cần viết tay.
 */