package com.oceanmooc.backend.course.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record CategoryOrderRequest(Long parentId, @NotEmpty(
   message = "ids must not be empty"
) List<@NotNull Long> ids) {
}
