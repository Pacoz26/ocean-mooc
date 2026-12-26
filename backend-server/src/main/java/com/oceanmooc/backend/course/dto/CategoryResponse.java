package com.oceanmooc.backend.course.dto;

import java.time.Instant;

public record CategoryResponse(
        Long id,
        String name,
        Long parentId,
        int sortOrder,
        boolean enabled,
        Instant createdAt,
        Instant updatedAt
) {
}
