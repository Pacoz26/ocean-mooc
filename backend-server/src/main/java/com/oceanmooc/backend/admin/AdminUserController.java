package com.oceanmooc.backend.admin;

import com.oceanmooc.backend.admin.dto.AdminUserDtos;
import com.oceanmooc.backend.common.ApiResponse;
import com.oceanmooc.backend.course.dto.PageResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/users")
@RequiredArgsConstructor
public class AdminUserController {

    private final AdminUserService adminUserService;

    @GetMapping
    public ApiResponse<PageResponse<AdminUserDtos.AdminUserView>> list(
            @AuthenticationPrincipal UserDetails user,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String role,
            @RequestParam(required = false) String enabled,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ApiResponse.ok(adminUserService.list(
                user.getUsername(),
                keyword,
                role,
                enabled,
                page,
                size
        ));
    }

    @PatchMapping("/{userId}/enabled")
    public ApiResponse<AdminUserDtos.AdminUserView> setEnabled(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable Long userId,
            @RequestBody(required = false) AdminUserDtos.EnabledUpdate request
    ) {
        return ApiResponse.ok(adminUserService.setEnabled(user.getUsername(), userId, request));
    }

    @PutMapping("/{userId}/roles/TEACHER")
    public ApiResponse<AdminUserDtos.AdminUserView> grantTeacher(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable Long userId,
            @RequestBody(required = false) AdminUserDtos.RoleChange request
    ) {
        return ApiResponse.ok(adminUserService.grantTeacher(user.getUsername(), userId, request));
    }

    @DeleteMapping("/{userId}/roles/TEACHER")
    public ApiResponse<AdminUserDtos.AdminUserView> revokeTeacher(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable Long userId,
            @RequestBody(required = false) AdminUserDtos.RoleChange request
    ) {
        return ApiResponse.ok(adminUserService.revokeTeacher(user.getUsername(), userId, request));
    }
}
