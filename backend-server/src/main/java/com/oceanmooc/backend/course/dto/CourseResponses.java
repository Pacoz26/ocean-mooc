package com.oceanmooc.backend.course.dto;

import java.time.Instant;
import java.util.List;

import com.oceanmooc.backend.course.CourseStatus;
import com.oceanmooc.backend.course.ResourceStatus;

public final class CourseResponses {

    private CourseResponses() {
    }

    public record Summary(
            Long id,
            String courseName,
            String coverUrl,
            Long categoryId,
            CourseStatus status,
            long version,
            boolean everPublished,
            Instant updatedAt
    ) {
    }

    public record Detail(
            Long id,
            String courseName,
            String coverUrl,
            String description,
            Long categoryId,
            CourseStatus status,
            long version,
            boolean everPublished,
            Instant firstPublishedAt,
            Instant createdAt,
            Instant updatedAt,
            List<Chapter> chapters
    ) {
    }

    public record Chapter(
            Long id,
            String title,
            int sortOrder,
            List<Video> videos,
            List<Attachment> attachments
    ) {
    }

    public record Video(
            Long id,
            Long chapterId,
            String title,
            String url,
            int durationSeconds,
            ResourceStatus resourceStatus,
            Instant resourceCheckedAt,
            Long resourceCheckedBy,
            int sortOrder
    ) {
    }

    public record Attachment(
            Long id,
            Long chapterId,
            String name,
            String url,
            ResourceStatus resourceStatus,
            Instant resourceCheckedAt,
            Long resourceCheckedBy,
            int sortOrder
    ) {
    }
}
