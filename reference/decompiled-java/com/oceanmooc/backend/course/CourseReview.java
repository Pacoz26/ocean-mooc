package com.oceanmooc.backend.course;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Generated;

@Entity
@Table(
   name = "course_review"
)
public class CourseReview {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      name = "course_id",
      nullable = false
   )
   private Long courseId;
   @Column(
      name = "submitter_id",
      nullable = false
   )
   private Long submitterId;
   @Column(
      name = "reviewer_id"
   )
   private Long reviewerId;
   @Column(
      name = "submitted_version",
      nullable = false
   )
   private Long submittedVersion;
   @Column(
      name = "submitted_at",
      nullable = false
   )
   private Instant submittedAt;
   @Column(
      name = "reviewed_at"
   )
   private Instant reviewedAt;
   @Enumerated(EnumType.STRING)
   @Column(
      name = "review_status",
      nullable = false,
      length = 20
   )
   private ReviewStatus reviewStatus;
   @Column(
      name = "review_comment",
      length = 500
   )
   private String reviewComment;

   @Generated
   public static CourseReviewBuilder builder() {
      return new CourseReviewBuilder();
   }

   @Generated
   public Long getId() {
      return this.id;
   }

   @Generated
   public Long getCourseId() {
      return this.courseId;
   }

   @Generated
   public Long getSubmitterId() {
      return this.submitterId;
   }

   @Generated
   public Long getReviewerId() {
      return this.reviewerId;
   }

   @Generated
   public Long getSubmittedVersion() {
      return this.submittedVersion;
   }

   @Generated
   public Instant getSubmittedAt() {
      return this.submittedAt;
   }

   @Generated
   public Instant getReviewedAt() {
      return this.reviewedAt;
   }

   @Generated
   public ReviewStatus getReviewStatus() {
      return this.reviewStatus;
   }

   @Generated
   public String getReviewComment() {
      return this.reviewComment;
   }

   @Generated
   public void setId(final Long id) {
      this.id = id;
   }

   @Generated
   public void setCourseId(final Long courseId) {
      this.courseId = courseId;
   }

   @Generated
   public void setSubmitterId(final Long submitterId) {
      this.submitterId = submitterId;
   }

   @Generated
   public void setReviewerId(final Long reviewerId) {
      this.reviewerId = reviewerId;
   }

   @Generated
   public void setSubmittedVersion(final Long submittedVersion) {
      this.submittedVersion = submittedVersion;
   }

   @Generated
   public void setSubmittedAt(final Instant submittedAt) {
      this.submittedAt = submittedAt;
   }

   @Generated
   public void setReviewedAt(final Instant reviewedAt) {
      this.reviewedAt = reviewedAt;
   }

   @Generated
   public void setReviewStatus(final ReviewStatus reviewStatus) {
      this.reviewStatus = reviewStatus;
   }

   @Generated
   public void setReviewComment(final String reviewComment) {
      this.reviewComment = reviewComment;
   }

   @Generated
   public CourseReview() {
   }

   @Generated
   public CourseReview(final Long id, final Long courseId, final Long submitterId, final Long reviewerId, final Long submittedVersion, final Instant submittedAt, final Instant reviewedAt, final ReviewStatus reviewStatus, final String reviewComment) {
      this.id = id;
      this.courseId = courseId;
      this.submitterId = submitterId;
      this.reviewerId = reviewerId;
      this.submittedVersion = submittedVersion;
      this.submittedAt = submittedAt;
      this.reviewedAt = reviewedAt;
      this.reviewStatus = reviewStatus;
      this.reviewComment = reviewComment;
   }

   @Generated
   public static class CourseReviewBuilder {
      @Generated
      private Long id;
      @Generated
      private Long courseId;
      @Generated
      private Long submitterId;
      @Generated
      private Long reviewerId;
      @Generated
      private Long submittedVersion;
      @Generated
      private Instant submittedAt;
      @Generated
      private Instant reviewedAt;
      @Generated
      private ReviewStatus reviewStatus;
      @Generated
      private String reviewComment;

      @Generated
      CourseReviewBuilder() {
      }

      @Generated
      public CourseReviewBuilder id(final Long id) {
         this.id = id;
         return this;
      }

      @Generated
      public CourseReviewBuilder courseId(final Long courseId) {
         this.courseId = courseId;
         return this;
      }

      @Generated
      public CourseReviewBuilder submitterId(final Long submitterId) {
         this.submitterId = submitterId;
         return this;
      }

      @Generated
      public CourseReviewBuilder reviewerId(final Long reviewerId) {
         this.reviewerId = reviewerId;
         return this;
      }

      @Generated
      public CourseReviewBuilder submittedVersion(final Long submittedVersion) {
         this.submittedVersion = submittedVersion;
         return this;
      }

      @Generated
      public CourseReviewBuilder submittedAt(final Instant submittedAt) {
         this.submittedAt = submittedAt;
         return this;
      }

      @Generated
      public CourseReviewBuilder reviewedAt(final Instant reviewedAt) {
         this.reviewedAt = reviewedAt;
         return this;
      }

      @Generated
      public CourseReviewBuilder reviewStatus(final ReviewStatus reviewStatus) {
         this.reviewStatus = reviewStatus;
         return this;
      }

      @Generated
      public CourseReviewBuilder reviewComment(final String reviewComment) {
         this.reviewComment = reviewComment;
         return this;
      }

      @Generated
      public CourseReview build() {
         return new CourseReview(this.id, this.courseId, this.submitterId, this.reviewerId, this.submittedVersion, this.submittedAt, this.reviewedAt, this.reviewStatus, this.reviewComment);
      }

      @Generated
      public String toString() {
         Long var10000 = this.id;
         return "CourseReview.CourseReviewBuilder(id=" + var10000 + ", courseId=" + this.courseId + ", submitterId=" + this.submitterId + ", reviewerId=" + this.reviewerId + ", submittedVersion=" + this.submittedVersion + ", submittedAt=" + String.valueOf(this.submittedAt) + ", reviewedAt=" + String.valueOf(this.reviewedAt) + ", reviewStatus=" + String.valueOf(this.reviewStatus) + ", reviewComment=" + this.reviewComment + ")";
      }
   }
}
