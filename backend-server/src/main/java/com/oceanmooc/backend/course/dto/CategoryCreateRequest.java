package com.oceanmooc.backend.course.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CategoryCreateRequest(
        @NotBlank(message = "Category name is required")
        @Size(max = 64, message = "Category name must be at most 64 characters")
        String name,

        Long parentId,

        @Min(value = 0, message = "sortOrder must be non-negative")
        Integer sortOrder
) {
}
