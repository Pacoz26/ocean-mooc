package com.oceanmooc.backend.student.dto;

import com.oceanmooc.backend.course.CourseStatus;
import com.oceanmooc.backend.course.ResourceStatus;
import java.time.Instant;
import java.util.List;

public final class StudentCourseResponses {
   private StudentCourseResponses() {
   }

   public static record Category(Long id, String name, Long parentId, int sortOrder) {
   }

   public static record Summary(Long id, String courseName, String teacherName, String teacherUsername, Long categoryId, String categoryName, String coverUrl, boolean enrolled, long enrolledCount, Instant firstPublishedAt) {
   }

   public static record Detail(Long id, String courseName, String teacherName, String teacherUsername, Long categoryId, String categoryName, String coverUrl, String description, boolean enrolled, long enrolledCount, Instant firstPublishedAt, int chapterCount, int videoCount, int totalDurationSeconds, List<Chapter> chapters) {
   }

   public static record Chapter(Long id, String title, int sortOrder, List<VideoOutline> videos, Long quizId) {
   }

   public static record VideoOutline(Long id, String title, int durationSeconds, int sortOrder) {
   }

   public static record EnrollmentResult(Long id, Long studentId, Long courseId, Instant joinedAt) {
   }

   public static record MyCourse(Long courseId, String courseName, String teacherName, Long categoryId, String categoryName, String coverUrl, CourseStatus status, boolean available, Instant joinedAt) {
   }

   public static record VideoAccess(Long id, Long chapterId, Long courseId, String chapterTitle, String courseName, String title, String url, int durationSeconds, ResourceStatus resourceStatus) {
   }

   public static record AttachmentAccess(Long id, Long chapterId, String chapterTitle, String name, String url, ResourceStatus resourceStatus, int sortOrder) {
   }
}
