package com.oceanmooc.backend.course.dto;

import jakarta.validation.constraints.Size;

public record CategoryUpdateRequest(
        @Size(max = 64, message = "Category name must be at most 64 characters")
        String name,

        Boolean enabled
) {
}
