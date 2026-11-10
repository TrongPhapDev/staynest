package vn.staynest.feature.user.admin;

import vn.staynest.security.ApiPaths;

import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import vn.staynest.dto.*;
import vn.staynest.feature.user.*;
import vn.staynest.feature.user.dto.*;

@RestController
@RequestMapping(ApiPaths.ADMIN + "/users")
@PreAuthorize("hasRole('ADMIN')")
public class UserAdminController {
    private final UserAdminService service;
    private final UserLifecycleService lifecycleService;

    public UserAdminController(UserAdminService service, UserLifecycleService lifecycleService) {
        this.service = service;
        this.lifecycleService = lifecycleService;
    }

    @PostMapping
    @org.springframework.web.bind.annotation.ResponseStatus(org.springframework.http.HttpStatus.CREATED)
    public ApiResponse<AdminUserResponse> create(@Valid @RequestBody CreateUserRequest request) {
        return ApiResponse.created("Tạo tài khoản thành công", service.create(request));
    }

    @GetMapping
    public ApiResponse<ResultPageDTO<AdminUserResponse>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) User.UserRole role,
            @RequestParam(required = false) User.UserStatus status) {
        return ApiResponse.success("Lấy danh sách User thành công", service.list(page, size, role, status));
    }

    @GetMapping("/{id}")
    public ApiResponse<AdminUserResponse> detail(@PathVariable Long id) {
        return ApiResponse.success("Lấy thông tin User thành công", service.detail(id));
    }

    @PatchMapping("/{id}")
    public ApiResponse<AdminUserResponse> updateStatus(@PathVariable Long id,
            @Valid @RequestBody UpdateUserStatusRequest request) {
        return ApiResponse.success("Cập nhật trạng thái User thành công", service.updateStatus(id, request));
    }

    @PatchMapping("/{id}/role")
    public ApiResponse<AdminUserResponse> role(
            @PathVariable Long id, @Valid @RequestBody UpdateUserRoleRequest request) {
        return ApiResponse.success("Cập nhật quyền thành công", lifecycleService.role(id, request));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        lifecycleService.delete(id);
        return ApiResponse.success("Xóa tài khoản thành công", null);
    }
}
