package com.oceanmooc.backend.course.dto;

import java.time.Instant;
import java.util.List;

public final class CourseReviewResponses {
   private CourseReviewResponses() {
   }

   public static record Review(Long reviewId, Long courseId, Long submitterId, Long reviewerId, Long submittedVersion, Instant submittedAt, Instant reviewedAt, String reviewStatus, String reviewComment) {
   }

   public static record SubmissionResult(CourseResponses.Detail course, Review review) {
   }

   public static record AdminCourseSummary(Long courseId, String courseName, String teacherName, String categoryName, String status, long version, Instant submittedAt, Long reviewId) {
   }

   public static record AdminCourseDetail(Long courseId, String courseName, String coverUrl, String description, Long categoryId, String categoryName, Long ownerId, String teacherName, String teacherUsername, String status, long version, boolean everPublished, Instant firstPublishedAt, Instant createdAt, Instant updatedAt, List<CourseResponses.Chapter> chapters, CompletenessResponse completeness, Review latestReview, List<Review> reviews) {
   }

   public static record AdminDecisionResult(AdminCourseDetail course, Review review) {
   }
}
