package vn.staynest.feature.user.dto;

public record UpdateUserRoleRequest(
        @jakarta.validation.constraints.NotNull vn.staynest.feature.user.User.UserRole role) {
    @com.fasterxml.jackson.annotation.JsonAnySetter
    public void reject(String key, Object value) {
        throw new IllegalArgumentException("Trường không được hỗ trợ: " + key);
    }
}
