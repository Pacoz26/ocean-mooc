package com.oceanmooc.backend.admin.dto;

import com.oceanmooc.backend.user.Role;
import java.time.Instant;
import java.util.List;

public final class AdminUserDtos {
   private AdminUserDtos() {
   }

   public static record AdminUserView(Long id, String username, String email, String displayName, Role primaryRole, List<Role> roles, boolean enabled, Instant createdAt, Instant updatedAt) {
   }

   public static record EnabledUpdate(Boolean enabled, String reason) {
   }

   public static record RoleChange(String reason) {
   }
}
