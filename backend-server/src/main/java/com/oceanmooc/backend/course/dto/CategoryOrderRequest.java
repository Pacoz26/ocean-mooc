package com.oceanmooc.backend.course.dto;

import java.util.List;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

public record CategoryOrderRequest(
        Long parentId,

        @NotEmpty(message = "ids must not be empty")
        List<@NotNull Long> ids
) {
}
