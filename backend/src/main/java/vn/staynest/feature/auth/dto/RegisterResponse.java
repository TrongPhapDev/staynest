package vn.staynest.feature.auth.dto;

import java.time.LocalDateTime;

import vn.staynest.feature.user.User;

public record RegisterResponse(
        Long id, String fullName, String email,
        String role, LocalDateTime createdAt) {
                                                                              
    public static RegisterResponse fromEntity(User user) {
        return new RegisterResponse(user.getId(), user.getFullName(), user.getEmail(), user.getRole().name(),
                user.getCreatedAt());
    }
}
