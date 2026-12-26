package com.oceanmooc.backend.course.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class CourseReviewRequests {

    private CourseReviewRequests() {
    }

    public record SubmitRequest(
            @NotNull(message = "version is required")
            Long version
    ) {
    }

    public record ReviseRequest(
            @NotNull(message = "version is required")
            Long version
    ) {
    }

    public record DecisionRequest(
            @NotNull(message = "reviewId is required")
            Long reviewId,

            @NotNull(message = "version is required")
            Long version,

            @Size(max = 500, message = "comment must be at most 500 characters")
            String comment
    ) {
    }

    public record OfflineRequest(
            Long reviewId,

            @NotNull(message = "version is required")
            Long version,

            @NotBlank(message = "comment is required")
            @Size(max = 500, message = "comment must be at most 500 characters")
            String comment
    ) {
    }
}
