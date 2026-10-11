package vn.staynest.feature.auth.dto;

import java.time.LocalDateTime;

import vn.staynest.feature.user.User;

public record RegisterResponse(
        Long id, String fullName, String email,
        String role, LocalDateTime createdAt) {
    // static factory method : tạo DTO từ entity - giữ mapping logic trong DTO
    public static RegisterResponse fromEntity(User user) {
        return new RegisterResponse(user.getId(), user.getFullName(), user.getEmail(), user.getRole().name(),
                user.getCreatedAt());
    }
}
