package com.oceanmooc.backend.auth.dto;

import com.oceanmooc.backend.user.Role;
import java.util.List;

public record UserProfile(Long id, String username, String email, Role role, String displayName, List<Role> roles) {
}
