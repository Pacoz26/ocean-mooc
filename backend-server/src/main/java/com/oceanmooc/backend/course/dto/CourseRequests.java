package com.oceanmooc.backend.course.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class CourseRequests {

    private CourseRequests() {
    }

    public record Create(
            @NotBlank(message = "courseName is required")
            @Size(max = 120, message = "courseName must be at most 120 characters")
            String courseName,

            @Size(max = 512, message = "coverUrl must be at most 512 characters")
            String coverUrl,

            @Size(max = 2000, message = "description must be at most 2000 characters")
            String description,

            Long categoryId
    ) {
    }

    public record Update(
            @NotBlank(message = "courseName is required")
            @Size(max = 120, message = "courseName must be at most 120 characters")
            String courseName,

            @Size(max = 512, message = "coverUrl must be at most 512 characters")
            String coverUrl,

            @Size(max = 2000, message = "description must be at most 2000 characters")
            String description,

            Long categoryId,

            @NotNull(message = "version is required")
            Long version
    ) {
    }

    public record ChapterRequest(
            @NotBlank(message = "title is required")
            @Size(max = 120, message = "title must be at most 120 characters")
            String title,

            @NotNull(message = "courseVersion is required")
            Long courseVersion
    ) {
    }

    public record VideoRequest(
            @NotBlank(message = "title is required")
            @Size(max = 120, message = "title must be at most 120 characters")
            String title,

            @NotBlank(message = "url is required")
            @Size(max = 512, message = "url must be at most 512 characters")
            String url,

            @NotNull(message = "durationSeconds is required")
            @jakarta.validation.constraints.Min(value = 1, message = "durationSeconds must be positive")
            Integer durationSeconds,

            com.oceanmooc.backend.course.ResourceStatus resourceStatus,

            @NotNull(message = "courseVersion is required")
            Long courseVersion
    ) {
    }

    public record AttachmentRequest(
            @NotBlank(message = "name is required")
            @Size(max = 120, message = "name must be at most 120 characters")
            String name,

            @NotBlank(message = "url is required")
            @Size(max = 512, message = "url must be at most 512 characters")
            String url,

            com.oceanmooc.backend.course.ResourceStatus resourceStatus,

            @NotNull(message = "courseVersion is required")
            Long courseVersion
    ) {
    }

    public record OrderRequest(
            @NotEmpty(message = "ids must not be empty")
            java.util.List<@NotNull Long> ids,

            @NotNull(message = "courseVersion is required")
            Long courseVersion
    ) {
    }
}
