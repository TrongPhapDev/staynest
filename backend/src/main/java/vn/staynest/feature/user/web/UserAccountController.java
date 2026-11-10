package vn.staynest.feature.user.web;

import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import vn.staynest.dto.ApiResponse;
import vn.staynest.feature.auth.dto.AuthUserResponse;
import vn.staynest.feature.catalog.MediaUploadService;
import vn.staynest.feature.user.UserAvatarService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import vn.staynest.feature.user.UserProfileService;
import vn.staynest.feature.user.dto.UpdateProfileRequest;
import vn.staynest.security.ApiPaths;

@RestController
@RequestMapping({ApiPaths.GUEST + "/users/me", ApiPaths.PARTNER + "/users/me", ApiPaths.ADMIN + "/users/me"})
public class UserAccountController {
    private final UserProfileService profile;
    private final UserAvatarService avatars;
    private final MediaUploadService uploads;

    public UserAccountController(UserProfileService profile, UserAvatarService avatars, MediaUploadService uploads) {
        this.profile = profile;
        this.avatars = avatars;
        this.uploads = uploads;
    }

    @PatchMapping
    public ApiResponse<AuthUserResponse> update(@Valid @RequestBody UpdateProfileRequest request) {
        return ApiResponse.success("Cập nhật hồ sơ thành công", profile.update(request));
    }

    public record AvatarRequest(@Positive Long assetId) {
        @com.fasterxml.jackson.annotation.JsonAnySetter
        public void reject(String key, Object value) {
            throw new IllegalArgumentException("Trường không được hỗ trợ: " + key);
        }
    }

    @PatchMapping("/avatar")
    public ApiResponse<AuthUserResponse> attach(
            @Valid @RequestBody AvatarRequest request) {
        return ApiResponse.success("Cập nhật ảnh đại diện", avatars.attach(request.assetId()));
    }

    @PostMapping(value = "/avatar", consumes = "multipart/form-data")
    public ApiResponse<AuthUserResponse> upload(@RequestParam MultipartFile file)
            throws java.io.IOException {
        var photo = uploads.uploadAvatar(file.getBytes());
        return ApiResponse.success("Cập nhật ảnh đại diện", avatars.attach(photo.id()));
    }

    @DeleteMapping("/avatar")
    public ApiResponse<AuthUserResponse> clear() {
        return ApiResponse.success("Xóa ảnh đại diện", avatars.attach(null));
    }
}
