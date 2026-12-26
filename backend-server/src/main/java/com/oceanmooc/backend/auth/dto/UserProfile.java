package com.oceanmooc.backend.auth.dto;

import java.util.List;

import com.oceanmooc.backend.user.Role;

public record UserProfile(
        Long id,
        String username,
        String email,
        Role role,
        String displayName,
        List<Role> roles
) {
}
