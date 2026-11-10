package vn.staynest.feature.user.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.NotNull;
import vn.staynest.feature.user.User;

public record UpdateUserStatusRequest(@NotNull User.UserStatus status) {
    @JsonAnySetter
    public void rejectUnknown(String field, Object value) {
        throw new IllegalArgumentException("Trường không được hỗ trợ: " + field);
    }
}
