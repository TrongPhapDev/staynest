package vn.staynest.feature.auth.dto;

import vn.staynest.feature.user.User;

public record AuthUserResponse(
        Long id,
        String fullName,
        String email,
        String role,
        String avatarUrl) {
    public static AuthUserResponse fromEntity(User user) {
        return new AuthUserResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getRole().name(),
                user.getAvatar()==null?null:user.getAvatar().getUrl());
    }
}
