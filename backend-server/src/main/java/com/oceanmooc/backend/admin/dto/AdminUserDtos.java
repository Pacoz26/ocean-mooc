package com.oceanmooc.backend.admin.dto;

import java.time.Instant;
import java.util.List;

import com.oceanmooc.backend.user.Role;

public final class AdminUserDtos {

    private AdminUserDtos() {
    }

    public record AdminUserView(
            Long id,
            String username,
            String email,
            String displayName,
            Role primaryRole,
            List<Role> roles,
            boolean enabled,
            Instant createdAt,
            Instant updatedAt
    ) {
    }

    public record EnabledUpdate(
            Boolean enabled,
            String reason
    ) {
    }

    public record RoleChange(
            String reason
    ) {
    }
}
