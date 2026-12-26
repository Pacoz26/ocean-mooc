package com.oceanmooc.backend.course.dto;

import com.oceanmooc.backend.course.CourseStatus;
import com.oceanmooc.backend.course.ResourceStatus;
import java.time.Instant;
import java.util.List;

public final class CourseResponses {
   private CourseResponses() {
   }

   public static record Summary(Long id, String courseName, String coverUrl, Long categoryId, CourseStatus status, long version, boolean everPublished, Instant updatedAt) {
   }

   public static record Detail(Long id, String courseName, String coverUrl, String description, Long categoryId, CourseStatus status, long version, boolean everPublished, Instant firstPublishedAt, Instant createdAt, Instant updatedAt, List<Chapter> chapters) {
   }

   public static record Chapter(Long id, String title, int sortOrder, List<Video> videos, List<Attachment> attachments) {
   }

   public static record Video(Long id, Long chapterId, String title, String url, int durationSeconds, ResourceStatus resourceStatus, Instant resourceCheckedAt, Long resourceCheckedBy, int sortOrder) {
   }

   public static record Attachment(Long id, Long chapterId, String name, String url, ResourceStatus resourceStatus, Instant resourceCheckedAt, Long resourceCheckedBy, int sortOrder) {
   }
}
