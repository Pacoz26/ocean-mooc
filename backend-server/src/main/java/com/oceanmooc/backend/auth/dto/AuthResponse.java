package com.oceanmooc.backend.auth.dto;

public record AuthResponse(
        String accessToken,
        UserProfile profile
) {
}
